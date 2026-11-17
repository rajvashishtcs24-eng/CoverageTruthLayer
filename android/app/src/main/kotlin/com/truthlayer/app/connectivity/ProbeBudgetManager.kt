package com.truthlayer.app.connectivity

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class BudgetStatus(
    val canProbe: Boolean,
    val probesToday: Int,
    val maxProbesPerDay: Int,
    val bytesTransferredToday: Long,
    val maxBytesPerDay: Long,
    val batteryLevel: Int,
    val batteryTemperatureC: Float,
    val isBatteryLow: Boolean,
    val isBatteryOverheating: Boolean,
    val reasonBlocked: String? = null
)

class ProbeBudgetManager(
    private val context: Context,
    val maxProbesPerDay: Int = 200,
    val maxBytesPerDay: Long = 10 * 1024 * 1024L // 10 MB
) {
    private var currentDateStr: String = getTodayDateStr()
    var probesToday: Int = 0
        private set
    var bytesTransferredToday: Long = 0L
        private set

    private fun getTodayDateStr(): String {
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
    }

    private fun checkDateReset() {
        val today = getTodayDateStr()
        if (today != currentDateStr) {
            currentDateStr = today
            probesToday = 0
            bytesTransferredToday = 0L
        }
    }

    fun recordProbe(bytesTransferred: Long = 0L) {
        checkDateReset()
        probesToday++
        bytesTransferredToday += bytesTransferred
    }

    fun getBatteryInfo(): Pair<Int, Float> {
        val batteryIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        val tempRaw = batteryIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0

        val batteryPercent = if (level >= 0 && scale > 0) (level * 100) / scale else 50
        val tempC = tempRaw / 10.0f
        return Pair(batteryPercent, tempC)
    }

    fun evaluateBudget(): BudgetStatus {
        checkDateReset()
        val (batteryLevel, batteryTempC) = getBatteryInfo()

        val isBatteryLow = batteryLevel in 1..14
        val isBatteryOverheating = batteryTempC > 45.0f
        val isProbeLimitReached = probesToday >= maxProbesPerDay
        val isByteLimitReached = bytesTransferredToday >= maxBytesPerDay

        val reason = when {
            isBatteryLow -> "Battery level is below 15% ($batteryLevel%). Probing suspended to prevent drain."
            isBatteryOverheating -> "Battery temperature exceeds 45°C (${batteryTempC}°C). Probing paused for thermal safety."
            isProbeLimitReached -> "Daily probe budget reached ($probesToday / $maxProbesPerDay probes)."
            isByteLimitReached -> "Daily mobile data budget reached (${bytesTransferredToday / (1024 * 1024)} / ${maxBytesPerDay / (1024 * 1024)} MB)."
            else -> null
        }

        return BudgetStatus(
            canProbe = reason == null,
            probesToday = probesToday,
            maxProbesPerDay = maxProbesPerDay,
            bytesTransferredToday = bytesTransferredToday,
            maxBytesPerDay = maxBytesPerDay,
            batteryLevel = batteryLevel,
            batteryTemperatureC = batteryTempC,
            isBatteryLow = isBatteryLow,
            isBatteryOverheating = isBatteryOverheating,
            reasonBlocked = reason
        )
    }
}
