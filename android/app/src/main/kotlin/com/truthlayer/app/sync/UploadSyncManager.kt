package com.truthlayer.app.sync

import com.truthlayer.app.repository.MeasurementRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.util.UUID

class UploadSyncManager(
    private val repository: MeasurementRepository,
    private val contributorId: String
) {
    private val client = OkHttpClient()

    suspend fun syncPending(backendBaseUrl: String): Boolean = withContext(Dispatchers.IO) {
        val radioRecords = repository.getPendingRadio()
        val probeRecords = repository.getPendingProbes()

        if (radioRecords.isEmpty() && probeRecords.isEmpty()) return@withContext true

        val batchId = UUID.randomUUID().toString()
        val payload = JSONObject().apply {
            put("batch_id", batchId)
            put("contributor_id", contributorId)
            put("sent_at", System.currentTimeMillis())

            val radioArray = JSONArray()
            for (r in radioRecords) {
                radioArray.put(JSONObject().apply {
                    put("measurement_id", r.measurementId)
                    put("session_id", r.sessionId)
                    put("timestamp_ms", r.timestampMs)
                    put("network_type", r.networkType)
                    r.operatorMccMnc?.let { put("operator_mcc_mnc", it) }
                    r.rsrpDbm?.let { put("rsrp_dbm", it) }
                    r.rsrqDb?.let { put("rsrq_db", it) }
                    r.rssnrDb?.let { put("rssnr_db", it) }
                    put("h3_index_res9", r.h3IndexRes9)
                    r.locationAccuracyM?.let { put("location_accuracy_m", it.toDouble()) }
                    // Notice: cellId and tac are strictly EXCLUDED for privacy!
                })
            }
            put("measurements", radioArray)

            val probeArray = JSONArray()
            for (p in probeRecords) {
                probeArray.put(JSONObject().apply {
                    put("probe_id", p.probeId)
                    p.measurementId?.let { put("measurement_id", it) }
                    put("timestamp_ms", p.timestampMs)
                    put("target_endpoint", p.targetEndpoint)
                    p.dnsDurationMs?.let { put("dns_duration_ms", it) }
                    p.tcpDurationMs?.let { put("tcp_duration_ms", it) }
                    p.tlsDurationMs?.let { put("tls_duration_ms", it) }
                    p.httpResponseMs?.let { put("http_response_ms", it) }
                    put("transfer_size_bytes", p.transferSizeBytes)
                    p.httpStatusCode?.let { put("http_status_code", it) }
                    put("success", p.success)
                    p.failureStage?.let { put("failure_stage", it) }
                    p.errorDetail?.let { put("error_detail", it) }
                })
            }
            put("probes", probeArray)
        }

        val request = Request.Builder()
            .url("$backendBaseUrl/api/v1/measurements/batch")
            .post(payload.toString().toRequestBody("application/json".toMediaType()))
            .build()

        try {
            client.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val radioIds = radioRecords.map { it.measurementId }
                    val probeIds = probeRecords.map { it.probeId }
                    repository.markUploaded(radioIds, probeIds)
                    true
                } else {
                    false
                }
            }
        } catch (e: IOException) {
            false
        }
    }
}
