package com.truthlayer.m0.checks

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.PowerManager
import com.truthlayer.m0.data.BatteryResult

/**
 * M0 Spike: Reads battery state.
 * Used to establish a baseline before and after the survey session.
 */
class BatteryChecker(private val context: Context) {

    fun check(): BatteryResult {
        val batteryStatus: Intent? = IntentFilter(Intent.ACTION_BATTERY_CHANGED).let { ifilter ->
            context.registerReceiver(null, ifilter)
        }

        val level = batteryStatus?.let { intent ->
            val lvl = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
            val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
            if (lvl >= 0 && scale > 0) (lvl * 100 / scale.toFloat()).toInt() else null
        }

        val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
                         status == BatteryManager.BATTERY_STATUS_FULL

        val temperature = batteryStatus?.let {
            val temp = it.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE)
            if (temp != Int.MIN_VALUE) temp / 10.0f else null
        }

        val powerManager = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val isPowerSave = powerManager.isPowerSaveMode

        return BatteryResult(
            levelPercent = level,
            isCharging = isCharging,
            isPowerSaveMode = isPowerSave,
            temperature = temperature
        )
    }
}
