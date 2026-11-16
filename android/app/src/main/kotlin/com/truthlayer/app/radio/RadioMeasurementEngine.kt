package com.truthlayer.app.radio

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.truthlayer.app.domain.model.RadioObservation

class RadioMeasurementEngine(private val context: Context) {

    private val telephonyManager =
        context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager

    fun hasPermissions(): Boolean {
        val fineLocation = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        val phoneState = ContextCompat.checkSelfPermission(
            context,
            android.Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED

        return fineLocation && phoneState
    }

    @SuppressLint("MissingPermission")
    fun collectObservation(
        locationAccuracyM: Float? = null,
        h3Index: String = "891f1d4847fffff"
    ): RadioObservation? {
        if (!hasPermissions() || telephonyManager == null) return null

        val operatorName = telephonyManager.networkOperatorName.takeIf { it.isNotBlank() }
        val operatorMccMnc = telephonyManager.networkOperator.takeIf { it.isNotBlank() }

        val cellInfos = telephonyManager.allCellInfo ?: return null

        // Prioritize registered serving cells
        val registeredCell = cellInfos.firstOrNull { it.isRegistered } ?: cellInfos.firstOrNull()
            ?: return null

        return TelephonyParser.parseCellInfo(
            cellInfo = registeredCell,
            operatorName = operatorName,
            operatorMccMnc = operatorMccMnc,
            locationAccuracyM = locationAccuracyM,
            h3Index = h3Index
        )
    }
}
