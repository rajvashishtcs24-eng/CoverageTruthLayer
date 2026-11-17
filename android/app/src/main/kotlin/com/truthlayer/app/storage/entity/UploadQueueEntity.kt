package com.truthlayer.app.storage.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Durable offline upload queue item representing a batch of measurements
 * queued for backend transmission.
 *
 * Status Lifecycle:
 * - PENDING: Enqueued locally, awaiting transmission.
 * - IN_FLIGHT: Actively being transmitted to backend.
 * - UPLOADED: Confirmed received and accepted (HTTP 202) by backend.
 * - FAILED: Transmission attempt failed; eligible for retry.
 */
@Entity(
    tableName = "upload_queue",
    indices = [
        Index("sessionId"),
        Index("status")
    ]
)
data class UploadQueueEntity(
    @PrimaryKey
    val queueId: String,
    val sessionId: String,
    val status: String = "PENDING",
    val recordCount: Int,
    val payloadJson: String,
    val attemptCount: Int = 0,
    val createdAtMs: Long = System.currentTimeMillis(),
    val lastAttemptMs: Long? = null,
    val errorMessage: String? = null
)
