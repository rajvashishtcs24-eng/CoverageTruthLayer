package com.truthlayer.app.repository

import com.truthlayer.app.domain.model.ConnectivityResult
import com.truthlayer.app.domain.model.RadioObservation
import com.truthlayer.app.storage.TruthLayerDatabase
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import com.truthlayer.app.storage.entity.SurveySessionEntity
import kotlinx.coroutines.flow.Flow
import java.util.UUID

class MeasurementRepository(private val db: TruthLayerDatabase) {

    private val sessionDao = db.surveySessionDao()
    private val radioDao = db.radioMeasurementDao()
    private val probeDao = db.connectivityProbeDao()

    suspend fun createSession(
        deviceModel: String,
        androidVersion: Int,
        operatorName: String? = null
    ): String {
        val sessionId = UUID.randomUUID().toString()
        val session = SurveySessionEntity(
            sessionId = sessionId,
            startedAt = System.currentTimeMillis(),
            operatorName = operatorName,
            deviceModel = deviceModel,
            androidVersion = androidVersion,
            uploadStatus = "PENDING"
        )
        sessionDao.insertSession(session)
        return sessionId
    }

    suspend fun saveEpisode(
        sessionId: String,
        radio: RadioObservation,
        probe: ConnectivityResult?
    ) {
        val measurementId = UUID.randomUUID().toString()

        val radioEntity = RadioMeasurementEntity(
            measurementId = measurementId,
            sessionId = sessionId,
            timestampMs = radio.timestampMs,
            networkType = radio.networkType,
            operatorName = radio.operatorName,
            operatorMccMnc = radio.operatorMccMnc,
            rsrpDbm = radio.rsrpDbm,
            rsrqDb = radio.rsrqDb,
            rssnrDb = radio.rssnrDb,
            ssRsrpDbm = radio.ssRsrpDbm,
            ssRsrqDb = radio.ssRsrqDb,
            ssSinrDb = radio.ssSinrDb,
            h3IndexRes9 = radio.h3IndexRes9,
            locationAccuracyM = radio.locationAccuracyM,
            isRegistered = radio.isRegistered,
            isUploaded = 0
        )
        radioDao.insertMeasurement(radioEntity)

        if (probe != null) {
            val probeEntity = ConnectivityProbeEntity(
                probeId = UUID.randomUUID().toString(),
                measurementId = measurementId,
                sessionId = sessionId,
                timestampMs = probe.timestampMs,
                targetEndpoint = probe.targetUrl,
                dnsDurationMs = probe.dnsDurationMs,
                tcpDurationMs = probe.tcpDurationMs,
                tlsDurationMs = probe.tlsDurationMs,
                httpResponseMs = probe.httpResponseMs,
                transferSizeBytes = probe.transferSizeBytes,
                httpStatusCode = probe.httpStatusCode,
                success = probe.success,
                failureStage = probe.failureStage,
                errorDetail = probe.errorDetail,
                isUploaded = 0
            )
            probeDao.insertProbe(probeEntity)
        }
    }

    fun getAllSessions(): Flow<List<SurveySessionEntity>> = sessionDao.getAllSessions()

    suspend fun getPendingRadio(): List<RadioMeasurementEntity> = radioDao.getPendingUploads()

    suspend fun getPendingProbes(): List<ConnectivityProbeEntity> = probeDao.getPendingUploads()

    suspend fun markUploaded(radioIds: List<String>, probeIds: List<String>) {
        if (radioIds.isNotEmpty()) radioDao.markUploaded(radioIds)
        if (probeIds.isNotEmpty()) probeDao.markUploaded(probeIds)
    }
}
