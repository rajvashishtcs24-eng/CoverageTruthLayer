package com.truthlayer.app.sync

import com.truthlayer.app.repository.MeasurementRepository
import com.truthlayer.app.storage.entity.UploadQueueEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException
import java.util.concurrent.TimeUnit

class UploadSyncManager(
    private val repository: MeasurementRepository,
    private val contributorId: String
) {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    /**
     * Stages all pending radio and probe records into upload queue batches.
     * Returns the number of batches created.
     */
    suspend fun stagePendingRecords(sessionId: String): Int = withContext(Dispatchers.IO) {
        val pendingRadios = repository.getPendingRadio()
        val pendingProbes = repository.getPendingProbes()

        if (pendingRadios.isEmpty() && pendingProbes.isEmpty()) return@withContext 0

        val queueItem = repository.enqueueBatch(
            sessionId = sessionId,
            contributorId = contributorId,
            radioRecords = pendingRadios,
            probeRecords = pendingProbes
        )

        if (queueItem != null) 1 else 0
    }

    /**
     * Drains the pending upload queue by sending queued batches to the backend.
     * Returns true if all pending items were successfully transmitted.
     */
    suspend fun drainQueue(backendBaseUrl: String): Boolean = withContext(Dispatchers.IO) {
        val pendingItems = repository.getPendingQueueItems()
        if (pendingItems.isEmpty()) return@withContext true

        var allSucceeded = true

        for (item in pendingItems) {
            val success = uploadQueueItem(backendBaseUrl, item)
            if (!success) {
                allSucceeded = false
            }
        }

        allSucceeded
    }

    /**
     * Uploads a single queued item with atomic state transitions:
     * PENDING -> IN_FLIGHT -> UPLOADED (on 200/202) or FAILED (on error).
     */
    suspend fun uploadQueueItem(backendBaseUrl: String, item: UploadQueueEntity): Boolean = withContext(Dispatchers.IO) {
        // Mark IN_FLIGHT
        repository.updateQueueStatus(item.queueId, "IN_FLIGHT")

        val mediaType = "application/json; charset=utf-8".toMediaType()
        val request = Request.Builder()
            .url("$backendBaseUrl/api/v1/measurements/batch")
            .post(item.payloadJson.toRequestBody(mediaType))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful || response.code == 202) {
                    repository.markQueueItemUploaded(item.queueId)

                    // Extract and mark underlying records as uploaded
                    try {
                        val json = JSONObject(item.payloadJson)
                        val radioArray = json.optJSONArray("measurements")
                        val radioIds = mutableListOf<String>()
                        if (radioArray != null) {
                            for (i in 0 until radioArray.length()) {
                                radioIds.add(radioArray.getJSONObject(i).getString("measurement_id"))
                            }
                        }

                        val probeArray = json.optJSONArray("probes")
                        val probeIds = mutableListOf<String>()
                        if (probeArray != null) {
                            for (i in 0 until probeArray.length()) {
                                probeIds.add(probeArray.getJSONObject(i).getString("probe_id"))
                            }
                        }

                        repository.markUploaded(radioIds, probeIds)
                    } catch (e: Exception) {
                        // Queue item marked uploaded regardless
                    }

                    true
                } else {
                    val errorBody = response.body?.string() ?: "HTTP ${response.code}"
                    repository.updateQueueStatus(item.queueId, "FAILED", error = "Server returned ${response.code}: $errorBody")
                    false
                }
            }
        } catch (e: IOException) {
            repository.updateQueueStatus(item.queueId, "FAILED", error = e.localizedMessage ?: "Network error")
            false
        } catch (e: Exception) {
            repository.updateQueueStatus(item.queueId, "FAILED", error = e.localizedMessage ?: "Unexpected error")
            false
        }
    }

    /**
     * Direct sync: stages pending records and immediately attempts transmission.
     */
    suspend fun syncPending(backendBaseUrl: String, activeSessionId: String? = null): Boolean = withContext(Dispatchers.IO) {
        val sessionId = activeSessionId ?: "default-session"
        stagePendingRecords(sessionId)
        drainQueue(backendBaseUrl)
    }
}
