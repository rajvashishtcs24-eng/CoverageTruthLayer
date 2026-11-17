package com.truthlayer.app.domain.model

data class ConnectivityResult(
    val targetUrl: String,
    val dnsDurationMs: Long? = null,
    val tcpDurationMs: Long? = null,
    val tlsDurationMs: Long? = null,
    val httpResponseMs: Long? = null,
    val bodyTransferMs: Long? = null,
    val totalDurationMs: Long = 0L,
    val httpStatusCode: Int? = null,
    val transferSizeBytes: Long = 0L,
    val throughputKbps: Double? = null,
    val success: Boolean = false,
    val failureStage: String = "NONE", // DNS, TCP, TLS, HTTP, TRANSFER, NONE
    val errorDetail: String? = null,
    val activeTransport: String = "CELLULAR", // CELLULAR, WIFI, VPN, OTHER, NONE
    val isCellularTransport: Boolean = true,
    val serverHealthAtProbe: String = "HEALTHY",
    val timestampMs: Long = System.currentTimeMillis()
)
