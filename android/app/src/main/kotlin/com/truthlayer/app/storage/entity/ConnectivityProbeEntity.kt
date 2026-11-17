package com.truthlayer.app.storage.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "connectivity_probe",
    indices = [
        Index("measurementId"),
        Index("sessionId")
    ]
)
data class ConnectivityProbeEntity(
    @PrimaryKey
    val probeId: String,
    val measurementId: String? = null,
    val sessionId: String,
    val timestampMs: Long,
    val targetEndpoint: String,
    val dnsDurationMs: Long? = null,
    val tcpDurationMs: Long? = null,
    val tlsDurationMs: Long? = null,
    val httpResponseMs: Long? = null,
    val transferSizeBytes: Long = 0L,
    val httpStatusCode: Int? = null,
    val success: Boolean,
    val failureStage: String? = null,
    val errorDetail: String? = null,
    val serverHealthAtProbe: String? = null,
    val isPaired: Boolean = false,
    val isUploaded: Int = 0
)
