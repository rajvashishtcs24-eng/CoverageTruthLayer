package com.truthlayer.app.repository

import com.truthlayer.app.domain.model.ConnectivityResult
import com.truthlayer.app.domain.model.RadioObservation
import com.truthlayer.app.storage.TruthLayerDatabase
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import com.truthlayer.app.storage.entity.SurveySessionEntity
import com.truthlayer.app.storage.entity.UploadQueueEntity
import com.truthlayer.app.survey.PairingEngine
import kotlinx.coroutines.flow.Flow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class SessionStats(
    val sessionId: String,
    val radioCount: Int,
    val probeCount: Int,
    val successfulProbeCount: Int,
    val pairedCount: Int
)

class MeasurementRepository(private val db: TruthLayerDatabase) {

    private val sessionDao = db.surveySessionDao()
    private val radioDao = db.radioMeasurementDao()
    private val probeDao = db.connectivityProbeDao()
    private val uploadQueueDao = db.uploadQueueDao()

    suspend fun createSession(
        deviceModel: String,
        androidVersion: Int,
        operatorName: String? = null,
        notes: String? = null
    ): SurveySessionEntity {
        val sessionId = UUID.randomUUID().toString()
        val session = SurveySessionEntity(
            sessionId = sessionId,
            startedAt = System.currentTimeMillis(),
            operatorName = operatorName,
            deviceModel = deviceModel,
            androidVersion = androidVersion,
            uploadStatus = "PENDING",
            notes = notes
        )
        sessionDao.insertSession(session)
        return session
    }

    suspend fun stopSession(sessionId: String): SurveySessionEntity? {
        val existing = sessionDao.getSessionById(sessionId) ?: return null
        val radioCount = radioDao.getCountForSession(sessionId)
        val updated = existing.copy(
            endedAt = System.currentTimeMillis(),
            measurementCount = radioCount
        )
        sessionDao.updateSession(updated)
        return updated
    }

    suspend fun saveRadioMeasurement(
        sessionId: String,
        radio: RadioObservation
    ): RadioMeasurementEntity {
        val entity = PairingEngine.toRadioEntity(radio, sessionId)
        radioDao.insertMeasurement(entity)
        return entity
    }

    suspend fun saveConnectivityProbe(
        sessionId: String,
        probe: ConnectivityResult,
        serverHealth: String? = null
    ): ConnectivityProbeEntity {
        // Query candidate radios in the last 15 seconds to evaluate ±5s window
        val windowStart = probe.timestampMs - (PairingEngine.PAIRING_WINDOW_MS * 2)
        val candidateRadios = radioDao.getRecentMeasurements(sessionId, windowStart)
        val entity = PairingEngine.pairProbe(probe, sessionId, candidateRadios, serverHealth)
        probeDao.insertProbe(entity)
        return entity
    }

    suspend fun saveEpisode(
        sessionId: String,
        radio: RadioObservation,
        probe: ConnectivityResult?,
        serverHealth: String? = null
    ): Pair<RadioMeasurementEntity, ConnectivityProbeEntity?> {
        val radioEntity = saveRadioMeasurement(sessionId, radio)
        val probeEntity = if (probe != null) {
            val entity = PairingEngine.pairProbe(
                probe = probe,
                sessionId = sessionId,
                candidateRadios = listOf(radioEntity),
                serverHealth = serverHealth
            )
            probeDao.insertProbe(entity)
            entity
        } else null
        return Pair(radioEntity, probeEntity)
    }

    suspend fun getSessionStats(sessionId: String): SessionStats {
        val radioCount = radioDao.getCountForSession(sessionId)
        val probeCount = probeDao.getCountForSession(sessionId)
        val successCount = probeDao.getSuccessCountForSession(sessionId)
        val pairedCount = probeDao.getPairedCountForSession(sessionId)
        return SessionStats(
            sessionId = sessionId,
            radioCount = radioCount,
            probeCount = probeCount,
            successfulProbeCount = successCount,
            pairedCount = pairedCount
        )
    }

    fun getAllSessions(): Flow<List<SurveySessionEntity>> = sessionDao.getAllSessions()

    suspend fun getSessionById(sessionId: String): SurveySessionEntity? =
        sessionDao.getSessionById(sessionId)

    suspend fun getPendingRadio(): List<RadioMeasurementEntity> = radioDao.getPendingUploads()

    suspend fun getPendingProbes(): List<ConnectivityProbeEntity> = probeDao.getPendingUploads()

    suspend fun markUploaded(radioIds: List<String>, probeIds: List<String>) {
        if (radioIds.isNotEmpty()) radioDao.markUploaded(radioIds)
        if (probeIds.isNotEmpty()) probeDao.markUploaded(probeIds)
    }

    // --- Upload Queue Operations ---

    suspend fun enqueueBatch(
        sessionId: String,
        contributorId: String,
        radioRecords: List<RadioMeasurementEntity>,
        probeRecords: List<ConnectivityProbeEntity>
    ): UploadQueueEntity? {
        if (radioRecords.isEmpty() && probeRecords.isEmpty()) return null

        val queueId = UUID.randomUUID().toString()
        val payload = JSONObject().apply {
            put("batch_id", queueId)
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
                    r.ssRsrpDbm?.let { put("ss_rsrp_dbm", it) }
                    r.ssRsrqDb?.let { put("ss_rsrq_db", it) }
                    r.ssSinrDb?.let { put("ss_sinr_db", it) }
                    put("h3_index_res9", r.h3IndexRes9)
                    r.locationAccuracyM?.let { put("location_accuracy_m", it.toDouble()) }
                    // PRIVACY: cellId and tac are strictly EXCLUDED from payload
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
                    p.serverHealthAtProbe?.let { put("server_health_at_probe", it) }
                })
            }
            put("probes", probeArray)
        }

        val totalRecords = radioRecords.size + probeRecords.size
        val queueItem = UploadQueueEntity(
            queueId = queueId,
            sessionId = sessionId,
            status = "PENDING",
            recordCount = totalRecords,
            payloadJson = payload.toString()
        )
        uploadQueueDao.insertItem(queueItem)
        return queueItem
    }

    suspend fun getPendingQueueItems(limit: Int = 50): List<UploadQueueEntity> =
        uploadQueueDao.getPendingItems(limit)

    fun observeAllQueueItems(): Flow<List<UploadQueueEntity>> =
        uploadQueueDao.getAllItems()

    suspend fun updateQueueStatus(
        queueId: String,
        status: String,
        error: String? = null
    ) {
        uploadQueueDao.updateStatus(queueId, status, System.currentTimeMillis(), error)
    }

    suspend fun markQueueItemUploaded(queueId: String) {
        uploadQueueDao.markUploaded(queueId, System.currentTimeMillis())
    }

    suspend fun getQueueCountByStatus(status: String): Int =
        uploadQueueDao.getCountByStatus(status)

    fun observeQueueCountByStatus(status: String): Flow<Int> =
        uploadQueueDao.observeCountByStatus(status)
}
