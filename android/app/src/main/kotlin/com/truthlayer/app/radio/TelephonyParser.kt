package com.truthlayer.app.radio

import android.os.Build
import android.telephony.CellInfo
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthLte
import android.telephony.CellSignalStrengthNr
import com.truthlayer.app.domain.model.RadioObservation

object TelephonyParser {

    private const val UNAVAILABLE_SENTINEL = Int.MAX_VALUE

    fun sanitizeSentinel(value: Int): Int? {
        return if (value == UNAVAILABLE_SENTINEL || value == Int.MIN_VALUE) null else value
    }

    fun parseCellInfo(
        cellInfo: CellInfo,
        operatorName: String?,
        operatorMccMnc: String?,
        locationAccuracyM: Float? = null,
        h3Index: String = "891f1d4847fffff"
    ): RadioObservation? {
        val nowMs = System.currentTimeMillis()

        return when (cellInfo) {
            is CellInfoLte -> {
                val signal = cellInfo.cellSignalStrength
                val rsrp = sanitizeSentinel(signal.rsrp)
                val rsrq = sanitizeSentinel(signal.rsrq)
                val rssnr = sanitizeSentinel(signal.rssnr)
                val level = signal.level

                RadioObservation(
                    networkType = "LTE",
                    operatorName = operatorName,
                    operatorMccMnc = operatorMccMnc,
                    rsrpDbm = rsrp,
                    rsrqDb = rsrq,
                    rssnrDb = rssnr,
                    signalLevel = level,
                    isRegistered = cellInfo.isRegistered,
                    timestampMs = nowMs,
                    h3IndexRes9 = h3Index,
                    locationAccuracyM = locationAccuracyM
                )
            }
            is CellInfoNr -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val signal = cellInfo.cellSignalStrength as? CellSignalStrengthNr
                    val ssRsrp = signal?.let { sanitizeSentinel(it.ssRsrp) }
                    val ssRsrq = signal?.let { sanitizeSentinel(it.ssRsrq) }
                    val ssSinr = signal?.let { sanitizeSentinel(it.ssSinr) }
                    val level = signal?.level ?: 0

                    RadioObservation(
                        networkType = "NR",
                        operatorName = operatorName,
                        operatorMccMnc = operatorMccMnc,
                        ssRsrpDbm = ssRsrp,
                        ssRsrqDb = ssRsrq,
                        ssSinrDb = ssSinr,
                        signalLevel = level,
                        isRegistered = cellInfo.isRegistered,
                        timestampMs = nowMs,
                        h3IndexRes9 = h3Index,
                        locationAccuracyM = locationAccuracyM
                    )
                } else {
                    null
                }
            }
            is CellInfoWcdma -> {
                val signal = cellInfo.cellSignalStrength
                RadioObservation(
                    networkType = "WCDMA",
                    operatorName = operatorName,
                    operatorMccMnc = operatorMccMnc,
                    signalLevel = signal.level,
                    isRegistered = cellInfo.isRegistered,
                    timestampMs = nowMs,
                    h3IndexRes9 = h3Index,
                    locationAccuracyM = locationAccuracyM
                )
            }
            else -> null
        }
    }
}
