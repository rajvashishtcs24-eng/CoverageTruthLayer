package com.truthlayer.app.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build

data class TransportStatus(
    val activeTransport: String, // CELLULAR, WIFI, VPN, NONE, OTHER
    val isCellular: Boolean,
    val hasInternet: Boolean,
    val isValidated: Boolean,
    val warningMessage: String? = null
)

class TransportValidator(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun evaluateTransport(): TransportStatus {
        val cm = connectivityManager ?: return TransportStatus(
            activeTransport = "NONE",
            isCellular = false,
            hasInternet = false,
            isValidated = false,
            warningMessage = "Connectivity service unavailable."
        )

        val activeNetwork = cm.activeNetwork ?: return TransportStatus(
            activeTransport = "NONE",
            isCellular = false,
            hasInternet = false,
            isValidated = false,
            warningMessage = "No active network connection detected."
        )

        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return TransportStatus(
            activeTransport = "NONE",
            isCellular = false,
            hasInternet = false,
            isValidated = false,
            warningMessage = "Network capabilities could not be inspected."
        )

        val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
        val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
        val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
        val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

        val transportName = when {
            isVpn -> "VPN"
            isCellular -> "CELLULAR"
            isWifi -> "WIFI"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ETHERNET"
            else -> "OTHER"
        }

        val warning = when {
            isWifi -> "Wi-Fi is active. Observations on Wi-Fi are labeled and excluded from cellular-quality aggregation."
            isVpn -> "VPN is active. Network routing may distort operator latency."
            !hasInternet -> "Active network reports no internet capability."
            else -> null
        }

        return TransportStatus(
            activeTransport = transportName,
            isCellular = isCellular,
            hasInternet = hasInternet,
            isValidated = isValidated,
            warningMessage = warning
        )
    }
}
