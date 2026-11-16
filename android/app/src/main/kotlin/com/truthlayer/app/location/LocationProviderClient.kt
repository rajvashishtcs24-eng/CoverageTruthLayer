package com.truthlayer.app.location

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
import android.location.LocationManager
import com.google.android.gms.location.LocationServices
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

class LocationProviderClient(private val context: Context) {

    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val locationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    @SuppressLint("MissingPermission")
    suspend fun getLastKnownLocation(): Location? = withContext(Dispatchers.IO) {
        // Try FusedLocationProviderClient first with 2-second timeout
        val fusedLoc = withTimeoutOrNull(2000L) {
            try {
                var result: Location? = null
                fusedClient.lastLocation.addOnSuccessListener { loc ->
                    result = loc
                }
                result
            } catch (e: Exception) {
                null
            }
        }

        if (fusedLoc != null) return@withContext fusedLoc

        // Fallback to platform LocationManager (critical for Huawei / non-GMS devices)
        try {
            val gpsLoc = locationManager?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
            val netLoc = locationManager?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)

            when {
                gpsLoc != null && netLoc != null -> if (gpsLoc.time > netLoc.time) gpsLoc else netLoc
                gpsLoc != null -> gpsLoc
                netLoc != null -> netLoc
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}
