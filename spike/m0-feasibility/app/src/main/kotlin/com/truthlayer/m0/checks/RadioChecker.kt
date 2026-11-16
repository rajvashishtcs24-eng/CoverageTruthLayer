package com.truthlayer.m0.checks

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.*
import androidx.core.content.ContextCompat
import com.truthlayer.m0.data.*

/**
 * M0 Spike: Verifies TelephonyManager CellInfo availability.
 *
 * Key questions this checks:
 * 1. Can we get CellInfo at all?
 * 2. Are RSRP, RSRQ, RSSNR available or do they return Integer.MAX_VALUE (sentinel)?
 * 3. How fresh is the CellInfo timestamp?
 * 4. What network type is active?
 * 5. Are 5G NR metrics available?
 */
class RadioChecker(private val context: Context) {

    private val telephonyManager = context.getSystemService(Context.TELEPHONY_SERVICE) as TelephonyManager

    fun check(): RadioCheckResult {
        // Check permissions first
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            return RadioCheckResult(
                networkType = "UNKNOWN",
                operatorName = null,
                mccMnc = null,
                metrics = listOf(
                    RadioMetricResult("ALL_METRICS", MetricStatus.PERMISSION_DENIED, null, null,
                        "ACCESS_FINE_LOCATION not granted")
                ),
                cellInfoTimestampMs = null,
                cellInfoAgeMs = null,
                isRegistered = false,
                error = "Missing ACCESS_FINE_LOCATION permission"
            )
        }

        return try {
            val networkType = getNetworkTypeName()
            val operatorName = telephonyManager.networkOperatorName.takeIf { it.isNotEmpty() }
            val mccMnc = telephonyManager.networkOperator.takeIf { it.isNotEmpty() }

            // getAllCellInfo() — rate limited; may return cached data
            @Suppress("DEPRECATION")
            val cellInfoList: List<CellInfo>? = try {
                telephonyManager.allCellInfo
            } catch (se: SecurityException) {
                null
            }

            if (cellInfoList.isNullOrEmpty()) {
                return RadioCheckResult(
                    networkType = networkType,
                    operatorName = operatorName,
                    mccMnc = mccMnc,
                    metrics = listOf(
                        RadioMetricResult("CELL_INFO_LIST", MetricStatus.UNAVAILABLE, null, null,
                            "getAllCellInfo() returned null or empty list")
                    ),
                    cellInfoTimestampMs = null,
                    cellInfoAgeMs = null,
                    isRegistered = false,
                    error = "No CellInfo available"
                )
            }

            // Find the serving (registered) cell
            val servingCell = cellInfoList.firstOrNull { it.isRegistered } ?: cellInfoList.first()
            val timestampMs = servingCell.timeStamp / 1_000_000L  // nanoseconds -> milliseconds
            val ageMs = (System.nanoTime() - servingCell.timeStamp) / 1_000_000L

            val metrics = extractMetrics(servingCell)

            RadioCheckResult(
                networkType = networkType,
                operatorName = operatorName,
                mccMnc = mccMnc,
                metrics = metrics,
                cellInfoTimestampMs = timestampMs,
                cellInfoAgeMs = ageMs,
                isRegistered = servingCell.isRegistered,
                error = null
            )
        } catch (e: Exception) {
            RadioCheckResult(
                networkType = "UNKNOWN",
                operatorName = null,
                mccMnc = null,
                metrics = listOf(
                    RadioMetricResult("ALL_METRICS", MetricStatus.EXCEPTION, null, null, e.message ?: "Unknown exception")
                ),
                cellInfoTimestampMs = null,
                cellInfoAgeMs = null,
                isRegistered = false,
                error = e.message
            )
        }
    }

    private fun extractMetrics(cellInfo: CellInfo): List<RadioMetricResult> {
        return when (cellInfo) {
            is CellInfoLte -> extractLteMetrics(cellInfo)
            is CellInfoNr -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) extractNrMetrics(cellInfo)
                             else listOf(RadioMetricResult("NR_METRICS", MetricStatus.UNAVAILABLE, null, null, "Android < 10"))
            is CellInfoWcdma -> extractWcdmaMetrics(cellInfo)
            is CellInfoGsm -> extractGsmMetrics(cellInfo)
            else -> listOf(RadioMetricResult("UNKNOWN_CELL_TYPE", MetricStatus.UNAVAILABLE, null, null,
                cellInfo.javaClass.simpleName))
        }
    }

    private fun extractLteMetrics(cell: CellInfoLte): List<RadioMetricResult> {
        val ss = cell.cellSignalStrength
        val results = mutableListOf<RadioMetricResult>()

        // RSRP: range -140 to -44 dBm; Integer.MAX_VALUE = unavailable
        val rsrp = ss.rsrp
        results.add(RadioMetricResult(
            metricName = "LTE_RSRP",
            status = if (rsrp == Int.MAX_VALUE) MetricStatus.SENTINEL_VALUE else MetricStatus.AVAILABLE,
            value = if (rsrp == Int.MAX_VALUE) null else "$rsrp dBm",
            rawValue = rsrp,
            notes = "Range: -140 to -44 dBm. INT_MAX = unavailable."
        ))

        // RSRQ: range -20 to -3 dB; Integer.MAX_VALUE = unavailable
        val rsrq = ss.rsrq
        results.add(RadioMetricResult(
            metricName = "LTE_RSRQ",
            status = if (rsrq == Int.MAX_VALUE) MetricStatus.SENTINEL_VALUE else MetricStatus.AVAILABLE,
            value = if (rsrq == Int.MAX_VALUE) null else "$rsrq dB",
            rawValue = rsrq,
            notes = "Range: -20 to -3 dB. INT_MAX = unavailable."
        ))

        // RSSNR (proxy for SINR): range -200 to 300 (in units of 0.1 dB); Int.MAX_VALUE = unavailable
        val rssnr = ss.rssnr
        results.add(RadioMetricResult(
            metricName = "LTE_RSSNR",
            status = if (rssnr == Int.MAX_VALUE) MetricStatus.SENTINEL_VALUE else MetricStatus.AVAILABLE,
            value = if (rssnr == Int.MAX_VALUE) null else "$rssnr (0.1 dB units)",
            rawValue = rssnr,
            notes = "RS-SNR, proxy for SINR. Units: 0.1 dB. INT_MAX = unavailable."
        ))

        // Signal level (0-4) — always available
        results.add(RadioMetricResult(
            metricName = "LTE_SIGNAL_LEVEL",
            status = MetricStatus.AVAILABLE,
            value = "${ss.level} / 4",
            rawValue = ss.level,
            notes = "Platform signal level (0=none, 4=great). Always available."
        ))

        return results
    }

    private fun extractNrMetrics(cell: CellInfoNr): List<RadioMetricResult> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return listOf(RadioMetricResult("NR_ALL", MetricStatus.UNAVAILABLE, null, null, "Requires Android 10+"))
        }
        val ss = cell.cellSignalStrength as? CellSignalStrengthNr
            ?: return listOf(RadioMetricResult("NR_SIGNAL_STRENGTH", MetricStatus.UNAVAILABLE, null, null, "Cast failed"))

        val results = mutableListOf<RadioMetricResult>()

        // SS-RSRP
        val ssRsrp = ss.ssRsrp
        results.add(RadioMetricResult(
            metricName = "NR_SS_RSRP",
            status = if (ssRsrp == Int.MAX_VALUE) MetricStatus.SENTINEL_VALUE else MetricStatus.AVAILABLE,
            value = if (ssRsrp == Int.MAX_VALUE) null else "$ssRsrp dBm",
            rawValue = ssRsrp,
            notes = "5G NR SS-RSRP. INT_MAX = unavailable."
        ))

        // SS-RSRQ
        val ssRsrq = ss.ssRsrq
        results.add(RadioMetricResult(
            metricName = "NR_SS_RSRQ",
            status = if (ssRsrq == Int.MAX_VALUE) MetricStatus.SENTINEL_VALUE else MetricStatus.AVAILABLE,
            value = if (ssRsrq == Int.MAX_VALUE) null else "$ssRsrq dB",
            rawValue = ssRsrq,
            notes = "5G NR SS-RSRQ. INT_MAX = unavailable."
        ))

        // SS-SINR
        val ssSinr = ss.ssSinr
        results.add(RadioMetricResult(
            metricName = "NR_SS_SINR",
            status = if (ssSinr == Int.MAX_VALUE) MetricStatus.SENTINEL_VALUE else MetricStatus.AVAILABLE,
            value = if (ssSinr == Int.MAX_VALUE) null else "$ssSinr dB",
            rawValue = ssSinr,
            notes = "5G NR SS-SINR. INT_MAX = unavailable."
        ))

        return results
    }

    private fun extractWcdmaMetrics(cell: CellInfoWcdma): List<RadioMetricResult> {
        val ss = cell.cellSignalStrength
        return listOf(
            RadioMetricResult("WCDMA_RSCP", MetricStatus.AVAILABLE, "${ss.dbm} dBm", ss.dbm,
                "WCDMA RSCP. No RSRP/RSRQ for WCDMA.")
        )
    }

    private fun extractGsmMetrics(cell: CellInfoGsm): List<RadioMetricResult> {
        val ss = cell.cellSignalStrength
        return listOf(
            RadioMetricResult("GSM_RSSI", MetricStatus.AVAILABLE, "${ss.dbm} dBm", ss.dbm,
                "GSM RSSI. No RSRP/RSRQ for GSM.")
        )
    }

    private fun getNetworkTypeName(): String {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_PHONE_STATE)
            != PackageManager.PERMISSION_GRANTED) return "UNKNOWN_NO_PERMISSION"
        return when (telephonyManager.dataNetworkType) {
            TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
            TelephonyManager.NETWORK_TYPE_NR -> "NR (5G)"
            TelephonyManager.NETWORK_TYPE_HSDPA,
            TelephonyManager.NETWORK_TYPE_HSUPA,
            TelephonyManager.NETWORK_TYPE_HSPA,
            TelephonyManager.NETWORK_TYPE_HSPAP -> "WCDMA/HSPA"
            TelephonyManager.NETWORK_TYPE_EDGE,
            TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
            TelephonyManager.NETWORK_TYPE_UNKNOWN -> "UNKNOWN"
            else -> "OTHER(${telephonyManager.dataNetworkType})"
        }
    }
}
