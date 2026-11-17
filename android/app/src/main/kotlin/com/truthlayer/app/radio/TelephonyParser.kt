package com.truthlayer.app.radio

import android.os.Build
import android.os.SystemClock
import android.telephony.CellIdentityGsm
import android.telephony.CellIdentityLte
import android.telephony.CellIdentityNr
import android.telephony.CellIdentityWcdma
import android.telephony.CellInfo
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthGsm
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import android.telephony.CellSignalStrengthWcdma
import com.truthlayer.app.domain.model.NeighborCellSummary
import com.truthlayer.app.domain.model.RadioObservation

object TelephonyParser {

    const val UNAVAILABLE_INT = Int.MAX_VALUE
    const val UNAVAILABLE_MIN_INT = Int.MIN_VALUE

    /**
     * Sanitizes integer sentinel values.
     * Returns null if value is UNAVAILABLE_INT, UNAVAILABLE_MIN_INT, or zero when zero is an invalid signal reading.
     */
    fun sanitizeSentinel(value: Int, allowZero: Boolean = true): Int? {
        if (value == UNAVAILABLE_INT || value == UNAVAILABLE_MIN_INT) return null
        if (!allowZero && value == 0) return null
        return value
    }

    /**
     * Sanitizes LTE RSRP in dBm. Valid standard range is roughly -140 to -44 dBm.
     * Zero is never a valid cellular RSRP.
     */
    fun sanitizeLteRsrp(value: Int): Int? {
        val sanitized = sanitizeSentinel(value, allowZero = false) ?: return null
        return if (sanitized in -140..-44) sanitized else null
    }

    /**
     * Sanitizes LTE RSRQ in dB. Valid standard range is roughly -20 to -3 dB.
     */
    fun sanitizeLteRsrq(value: Int): Int? {
        val sanitized = sanitizeSentinel(value, allowZero = false) ?: return null
        return if (sanitized in -20..-3) sanitized else null
    }

    /**
     * Sanitizes LTE RSSNR (proxy for SINR). Units are in 0.1 dB (e.g. 100 = 10.0 dB).
     * Valid range: -200 to +300.
     */
    fun sanitizeLteRssnr(value: Int): Int? {
        val sanitized = sanitizeSentinel(value, allowZero = true) ?: return null
        return if (sanitized in -200..300) sanitized else null
    }

    /**
     * Sanitizes 5G SS-RSRP in dBm. Valid range is roughly -156 to -31 dBm.
     */
    fun sanitizeNrSsRsrp(value: Int): Int? {
        val sanitized = sanitizeSentinel(value, allowZero = false) ?: return null
        return if (sanitized in -156..-31) sanitized else null
    }

    /**
     * Sanitizes 5G SS-RSRQ in dB. Valid range is roughly -43 to 20 dB.
     */
    fun sanitizeNrSsRsrq(value: Int): Int? {
        val sanitized = sanitizeSentinel(value, allowZero = true) ?: return null
        return if (sanitized in -43..20) sanitized else null
    }

    /**
     * Sanitizes 5G SS-SINR in dB. Valid range is roughly -23 to 40 dB.
     */
    fun sanitizeNrSsSinr(value: Int): Int? {
        val sanitized = sanitizeSentinel(value, allowZero = true) ?: return null
        return if (sanitized in -23..40) sanitized else null
    }

    /**
     * Calculates CellInfo age in milliseconds and returns the age and freshness classification.
     */
    fun calculateCellAge(cellInfo: CellInfo): Pair<Long?, String> {
        val nowBootNanos = SystemClock.elapsedRealtimeNanos()
        val cellNanos = cellInfo.timeStamp

        if (cellNanos <= 0) {
            return Pair(null, "UNKNOWN")
        }

        val ageMs = (nowBootNanos - cellNanos) / 1_000_000L

        return when {
            ageMs < 0 || ageMs > 86_400_000L -> Pair(null, "CLOCK_SKEW")
            ageMs < 10_000L -> Pair(ageMs, "FRESH")
            else -> Pair(ageMs, "CACHED")
        }
    }

    /**
     * Parses a list of CellInfo records, isolating the primary registered serving cell
     * and aggregating neighboring cells.
     */
    fun parseAllCellInfo(
        cellInfos: List<CellInfo>?,
        operatorName: String?,
        operatorMccMnc: String?,
        locationAccuracyM: Float? = null,
        h3Index: String = "891f1d4847fffff"
    ): RadioObservation? {
        if (cellInfos.isNullOrEmpty()) return null

        // 1. Separate registered serving cells and neighbor cells
        val registeredCells = cellInfos.filter { it.isRegistered }
        val primaryServingCell = registeredCells.firstOrNull() ?: cellInfos.firstOrNull() ?: return null

        val neighborCells = cellInfos.filter { it != primaryServingCell }
        val neighborSummaries = neighborCells.mapNotNull { parseNeighbor(it) }

        // 2. Parse primary serving cell
        return parseSingleCellInfo(
            cellInfo = primaryServingCell,
            operatorName = operatorName,
            operatorMccMnc = operatorMccMnc,
            neighbors = neighborSummaries,
            locationAccuracyM = locationAccuracyM,
            h3Index = h3Index
        )
    }

    private fun parseNeighbor(cellInfo: CellInfo): NeighborCellSummary? {
        return when (cellInfo) {
            is CellInfoLte -> {
                val signal = cellInfo.cellSignalStrength
                val identity = cellInfo.cellIdentity
                val pci = sanitizeSentinel(identity.pci)?.takeIf { it in 0..503 }
                val rsrp = sanitizeLteRsrp(signal.rsrp)
                val rsrq = sanitizeLteRsrq(signal.rsrq)
                NeighborCellSummary(
                    networkType = "LTE",
                    pci = pci,
                    rsrpDbm = rsrp,
                    rsrqDb = rsrq,
                    signalLevel = signal.level
                )
            }
            is CellInfoNr -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val signal = cellInfo.cellSignalStrength as? CellSignalStrengthNr
                    val identity = cellInfo.cellIdentity as? CellIdentityNr
                    val pci = identity?.pci?.let { sanitizeSentinel(it) }?.takeIf { it in 0..1007 }
                    val ssRsrp = signal?.let { sanitizeNrSsRsrp(it.ssRsrp) }
                    val ssRsrq = signal?.let { sanitizeNrSsRsrq(it.ssRsrq) }
                    NeighborCellSummary(
                        networkType = "NR",
                        pci = pci,
                        rsrpDbm = ssRsrp,
                        rsrqDb = ssRsrq,
                        signalLevel = signal?.level ?: 0
                    )
                } else null
            }
            is CellInfoWcdma -> {
                val signal = cellInfo.cellSignalStrength
                val identity = cellInfo.cellIdentity
                val psc = sanitizeSentinel(identity.psc)?.takeIf { it in 0..511 }
                NeighborCellSummary(
                    networkType = "WCDMA",
                    pci = psc,
                    rsrpDbm = null,
                    rsrqDb = null,
                    signalLevel = signal.level
                )
            }
            is CellInfoGsm -> {
                val signal = cellInfo.cellSignalStrength
                NeighborCellSummary(
                    networkType = "GSM",
                    pci = null,
                    rsrpDbm = null,
                    rsrqDb = null,
                    signalLevel = signal.level
                )
            }
            else -> null
        }
    }

    fun parseSingleCellInfo(
        cellInfo: CellInfo,
        operatorName: String?,
        operatorMccMnc: String?,
        neighbors: List<NeighborCellSummary> = emptyList(),
        locationAccuracyM: Float? = null,
        h3Index: String = "891f1d4847fffff"
    ): RadioObservation? {
        val nowMs = System.currentTimeMillis()
        val (ageMs, ageStatus) = calculateCellAge(cellInfo)

        return when (cellInfo) {
            is CellInfoLte -> {
                val signal = cellInfo.cellSignalStrength
                val identity = cellInfo.cellIdentity

                val rsrp = sanitizeLteRsrp(signal.rsrp)
                val rsrq = sanitizeLteRsrq(signal.rsrq)
                val rssnr = sanitizeLteRssnr(signal.rssnr)
                val cqi = sanitizeSentinel(signal.cqi)?.takeIf { it in 1..15 }
                val ta = sanitizeSentinel(signal.timingAdvance)?.takeIf { it in 0..1282 }

                val pci = sanitizeSentinel(identity.pci)?.takeIf { it in 0..503 }
                val tac = sanitizeSentinel(identity.tac)?.takeIf { it in 0..65535 }
                val ci = sanitizeSentinel(identity.ci)?.toLong()?.takeIf { it in 0..268435455L }
                val earfcn = sanitizeSentinel(identity.earfcn)
                val bandwidth = sanitizeSentinel(identity.bandwidth)

                RadioObservation(
                    networkType = "LTE",
                    operatorName = operatorName,
                    operatorMccMnc = operatorMccMnc,
                    rsrpDbm = rsrp,
                    rsrqDb = rsrq,
                    rssnrDb = rssnr,
                    signalLevel = signal.level,
                    isRegistered = cellInfo.isRegistered,
                    cellAgeMs = ageMs,
                    cellAgeStatus = ageStatus,
                    cellId = ci,
                    pci = pci,
                    tac = tac,
                    earfcn = earfcn,
                    bandwidth = bandwidth,
                    cqi = cqi,
                    timingAdvance = ta,
                    neighborCellCount = neighbors.size,
                    neighborCells = neighbors,
                    timestampMs = nowMs,
                    h3IndexRes9 = h3Index,
                    locationAccuracyM = locationAccuracyM
                )
            }

            is CellInfoNr -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val signal = cellInfo.cellSignalStrength as? CellSignalStrengthNr
                    val identity = cellInfo.cellIdentity as? CellIdentityNr

                    val ssRsrp = signal?.let { sanitizeNrSsRsrp(it.ssRsrp) }
                    val ssRsrq = signal?.let { sanitizeNrSsRsrq(it.ssRsrq) }
                    val ssSinr = signal?.let { sanitizeNrSsSinr(it.ssSinr) }
                    val level = signal?.level ?: 0

                    val pci = identity?.pci?.let { sanitizeSentinel(it) }?.takeIf { it in 0..1007 }
                    val tac = identity?.tac?.let { sanitizeSentinel(it) }?.takeIf { it in 0..16777215 }
                    val nci = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        identity?.nci?.takeIf { it != CellInfo.UNAVAILABLE_LONG }
                    } else null
                    val nrarfcn = identity?.nrarfcn?.let { sanitizeSentinel(it) }

                    RadioObservation(
                        networkType = "NR",
                        operatorName = operatorName,
                        operatorMccMnc = operatorMccMnc,
                        ssRsrpDbm = ssRsrp,
                        ssRsrqDb = ssRsrq,
                        ssSinrDb = ssSinr,
                        signalLevel = level,
                        isRegistered = cellInfo.isRegistered,
                        cellAgeMs = ageMs,
                        cellAgeStatus = ageStatus,
                        cellId = nci,
                        pci = pci,
                        tac = tac,
                        earfcn = nrarfcn,
                        neighborCellCount = neighbors.size,
                        neighborCells = neighbors,
                        timestampMs = nowMs,
                        h3IndexRes9 = h3Index,
                        locationAccuracyM = locationAccuracyM
                    )
                } else null
            }

            is CellInfoWcdma -> {
                val signal = cellInfo.cellSignalStrength
                val identity = cellInfo.cellIdentity
                val cid = sanitizeSentinel(identity.cid)?.toLong()?.takeIf { it in 0..268435455L }
                val lac = sanitizeSentinel(identity.lac)?.takeIf { it in 0..65535 }
                val psc = sanitizeSentinel(identity.psc)?.takeIf { it in 0..511 }

                RadioObservation(
                    networkType = "WCDMA",
                    operatorName = operatorName,
                    operatorMccMnc = operatorMccMnc,
                    signalLevel = signal.level,
                    isRegistered = cellInfo.isRegistered,
                    cellAgeMs = ageMs,
                    cellAgeStatus = ageStatus,
                    cellId = cid,
                    pci = psc,
                    tac = lac,
                    neighborCellCount = neighbors.size,
                    neighborCells = neighbors,
                    timestampMs = nowMs,
                    h3IndexRes9 = h3Index,
                    locationAccuracyM = locationAccuracyM
                )
            }

            is CellInfoGsm -> {
                val signal = cellInfo.cellSignalStrength
                val identity = cellInfo.cellIdentity
                val cid = sanitizeSentinel(identity.cid)?.toLong()?.takeIf { it in 0..65535L }
                val lac = sanitizeSentinel(identity.lac)?.takeIf { it in 0..65535 }

                RadioObservation(
                    networkType = "GSM",
                    operatorName = operatorName,
                    operatorMccMnc = operatorMccMnc,
                    signalLevel = signal.level,
                    isRegistered = cellInfo.isRegistered,
                    cellAgeMs = ageMs,
                    cellAgeStatus = ageStatus,
                    cellId = cid,
                    tac = lac,
                    neighborCellCount = neighbors.size,
                    neighborCells = neighbors,
                    timestampMs = nowMs,
                    h3IndexRes9 = h3Index,
                    locationAccuracyM = locationAccuracyM
                )
            }

            else -> null
        }
    }
}
