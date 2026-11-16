package com.truthlayer.app.domain.model

data class ConnectivityResult(
    val targetUrl: String,
    val dnsDurationMs: Long? = null,
    val tcpDurationMs: Long? = null,
    val tlsDurationMs: Long? = null,
    val httpResponseMs: Long? = null,
    val totalDurationMs: Long = 0L,
    val httpStatusCode: Int? = null,
    val transferSizeBytes: Long = 0L,
    val success: Boolean = false,
    val failureStage: String? = null,
    val errorDetail: String? = null,
    val isCellularTransport: Boolean = true,
    val timestampMs: Long = System.currentTimeMillis()
)
