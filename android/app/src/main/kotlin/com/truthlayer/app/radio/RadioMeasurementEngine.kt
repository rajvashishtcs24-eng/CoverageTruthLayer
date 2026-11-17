package com.truthlayer.app.radio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import android.telephony.CellInfo
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.truthlayer.app.domain.model.RadioObservation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext

class RadioMeasurementEngine(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    private var lastScanBootNanos: Long = 0L
    private var lastCachedObservation: RadioObservation? = null
    private val minScanIntervalNanos = 2_000_000_000L // 2 seconds debounce

    fun hasPermissions(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val phoneState = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        return fineLocation && phoneState
    }

    fun isTelephonyHardwareAvailable(): Boolean {
        if (telephonyManager == null) return false
        return telephonyManager.phoneType != TelephonyManager.PHONE_TYPE_NONE
    }

    fun isSimReady(): Boolean {
        if (telephonyManager == null) return false
        return telephonyManager.simState == TelephonyManager.SIM_STATE_READY
    }

    fun getDataNetworkTypeString(): String {
        if (telephonyManager == null || !hasPermissions()) return "UNKNOWN"
        return try {
            val netType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                telephonyManager.dataNetworkType
            } else {
                @Suppress("DEPRECATION")
                telephonyManager.networkType
            }
            when (netType) {
                TelephonyManager.NETWORK_TYPE_LTE -> "LTE"
                TelephonyManager.NETWORK_TYPE_NR -> "NR (5G)"
                TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSPA,
                TelephonyManager.NETWORK_TYPE_HSPAP,
                TelephonyManager.NETWORK_TYPE_UMTS -> "3G / WCDMA"
                TelephonyManager.NETWORK_TYPE_EDGE,
                TelephonyManager.NETWORK_TYPE_GPRS -> "2G / GSM"
                else -> "UNKNOWN ($netType)"
            }
        } catch (e: SecurityException) {
            "PERMISSION_DENIED"
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun collectObservation(
        locationAccuracyM: Float? = null,
        h3Index: String = "891f1d4847fffff",
        forceRefresh: Boolean = false
    ): RadioObservation? = withContext(Dispatchers.IO) {
        if (!hasPermissions() || telephonyManager == null) return@withContext null

        val nowBootNanos = SystemClock.elapsedRealtimeNanos()
        if (!forceRefresh && (nowBootNanos - lastScanBootNanos < minScanIntervalNanos)) {
            lastCachedObservation?.let { return@withContext it }
        }

        val operatorName = telephonyManager.networkOperatorName.takeIf { it.isNotBlank() }
        val operatorMccMnc = telephonyManager.networkOperator.takeIf { it.isNotBlank() }

        val cellInfos: List<CellInfo>? = try {
            telephonyManager.allCellInfo
        } catch (e: Exception) {
            null
        }

        val observation = TelephonyParser.parseAllCellInfo(
            cellInfos = cellInfos,
            operatorName = operatorName,
            operatorMccMnc = operatorMccMnc,
            locationAccuracyM = locationAccuracyM,
            h3Index = h3Index
        )

        lastScanBootNanos = nowBootNanos
        lastCachedObservation = observation

        return@withContext observation
    }

    /**
     * Continuous reactive flow that samples radio conditions at the specified interval.
     */
    fun observeRadio(
        intervalMs: Long = 5000L,
        locationAccuracyM: () -> Float? = { null },
        h3Index: () -> String = { "891f1d4847fffff" }
    ): Flow<RadioObservation?> = flow {
        while (true) {
            val obs = collectObservation(
                locationAccuracyM = locationAccuracyM(),
                h3Index = h3Index(),
                forceRefresh = true
            )
            emit(obs)
            delay(intervalMs)
        }
    }.flowOn(Dispatchers.IO)
}
