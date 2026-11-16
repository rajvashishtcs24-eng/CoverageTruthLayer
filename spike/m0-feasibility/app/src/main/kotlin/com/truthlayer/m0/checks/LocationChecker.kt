package com.truthlayer.m0.checks

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.truthlayer.m0.data.LocationResult as AppLocationResult
import com.google.android.gms.location.LocationResult as GmsLocationResult
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * M0 Spike: Tests location acquisition with FusedLocationProviderClient
 * and graceful fallback to Android platform LocationManager (essential for
 * Huawei / HMS devices where Google Play Services may not be natively present).
 */
class LocationChecker(private val context: Context) {

    private val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    private val systemLocationManager = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager

    suspend fun check(): AppLocationResult {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION)
            != PackageManager.PERMISSION_GRANTED) {
            return AppLocationResult(
                provider = null,
                latitudeApprox = null,
                longitudeApprox = null,
                accuracyM = null,
                altitudeM = null,
                fixTimeMs = null,
                error = "ACCESS_FINE_LOCATION not granted"
            )
        }

        val startMs = System.currentTimeMillis()

        // 1. Try FusedLocation last known (with 3-second timeout)
        val fusedLastKnown = withTimeoutOrNull(3000L) { getLastKnownFused() }
        if (fusedLastKnown != null) {
            val fixTimeMs = System.currentTimeMillis() - startMs
            return fusedLastKnown.toResult(fixTimeMs, "(fused last known)")
        }

        // 2. Try Android Platform LocationManager last known (instant fallback)
        val platformLastKnown = getPlatformLastKnown()
        if (platformLastKnown != null) {
            val fixTimeMs = System.currentTimeMillis() - startMs
            return platformLastKnown.toResult(fixTimeMs, "(platform last known)")
        }

        // 3. Request fresh location from FusedLocationProvider (15-second timeout)
        val freshLocation = withTimeoutOrNull(15_000L) { requestFreshFused() }
        if (freshLocation != null) {
            val fixTimeMs = System.currentTimeMillis() - startMs
            return freshLocation.toResult(fixTimeMs, "(fresh fused)")
        }

        val totalDurationMs = System.currentTimeMillis() - startMs
        return AppLocationResult(
            provider = null,
            latitudeApprox = null,
            longitudeApprox = null,
            accuracyM = null,
            altitudeM = null,
            fixTimeMs = totalDurationMs,
            error = "No location fix obtained within timeout (enable GPS/Location in device settings)"
        )
    }

    private suspend fun getLastKnownFused(): Location? =
        suspendCancellableCoroutine { cont ->
            try {
                fusedClient.lastLocation
                    .addOnSuccessListener { loc ->
                        if (cont.isActive) cont.resume(loc)
                    }
                    .addOnFailureListener {
                        if (cont.isActive) cont.resume(null)
                    }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }

    private fun getPlatformLastKnown(): Location? {
        val lm = systemLocationManager ?: return null
        return try {
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            providers.mapNotNull { provider ->
                try {
                    if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
                } catch (e: SecurityException) {
                    null
                }
            }.maxByOrNull { it.time }
        } catch (e: Exception) {
            null
        }
    }

    private suspend fun requestFreshFused(): Location? =
        suspendCancellableCoroutine { cont ->
            val request = LocationRequest.Builder(
                Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                5_000L
            ).setMaxUpdates(1).build()

            val callback = object : LocationCallback() {
                override fun onLocationResult(result: GmsLocationResult) {
                    try {
                        fusedClient.removeLocationUpdates(this)
                    } catch (e: Exception) {
                        // ignore
                    }
                    val loc = result.lastLocation ?: result.locations.lastOrNull()
                    if (cont.isActive) cont.resume(loc)
                }
            }

            try {
                fusedClient.requestLocationUpdates(request, callback, context.mainLooper)
                cont.invokeOnCancellation {
                    try {
                        fusedClient.removeLocationUpdates(callback)
                    } catch (e: Exception) {
                        // ignore
                    }
                }
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(null)
            }
        }

    private fun Location.toResult(fixTimeMs: Long, notes: String) = AppLocationResult(
        provider = "$provider $notes",
        latitudeApprox = Math.round(latitude * 1000.0) / 1000.0,
        longitudeApprox = Math.round(longitude * 1000.0) / 1000.0,
        accuracyM = accuracy,
        altitudeM = if (hasAltitude()) altitude else null,
        fixTimeMs = fixTimeMs,
        error = null
    )
}
