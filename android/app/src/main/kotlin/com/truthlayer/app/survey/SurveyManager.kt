package com.truthlayer.app.survey

import android.os.Build
import com.truthlayer.app.domain.model.ConnectivityResult
import com.truthlayer.app.domain.model.RadioObservation
import com.truthlayer.app.repository.MeasurementRepository
import com.truthlayer.app.repository.SessionStats
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import com.truthlayer.app.storage.entity.SurveySessionEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Manages survey session lifecycle, coordinating radio observations,
 * connectivity probes, ±5s pairing windows, and local persistence.
 */
class SurveyManager(
    private val repository: MeasurementRepository,
    private val defaultOperator: String? = null
) {
    private val scope = CoroutineScope(Dispatchers.IO)

    private val _activeSession = MutableStateFlow<SurveySessionEntity?>(null)
    val activeSession: StateFlow<SurveySessionEntity?> = _activeSession.asStateFlow()

    private val _isSurveyActive = MutableStateFlow(false)
    val isSurveyActive: StateFlow<Boolean> = _isSurveyActive.asStateFlow()

    private val _liveEpisodeCount = MutableStateFlow(0)
    val liveEpisodeCount: StateFlow<Int> = _liveEpisodeCount.asStateFlow()

    suspend fun startSurvey(notes: String? = null, operatorName: String? = defaultOperator): SurveySessionEntity = withContext(Dispatchers.IO) {
        val session = repository.createSession(
            deviceModel = Build.MODEL ?: "Generic Android",
            androidVersion = Build.VERSION.SDK_INT,
            operatorName = operatorName,
            notes = notes
        )
        _activeSession.value = session
        _isSurveyActive.value = true
        _liveEpisodeCount.value = 0
        session
    }

    suspend fun stopSurvey(): SurveySessionEntity? = withContext(Dispatchers.IO) {
        val current = _activeSession.value ?: return@withContext null
        val updated = repository.stopSession(current.sessionId)
        _activeSession.value = null
        _isSurveyActive.value = false
        updated
    }

    /**
     * Records a radio observation within the active survey session.
     * If no survey is active, an ad-hoc session is created.
     */
    suspend fun recordRadioObservation(radio: RadioObservation): RadioMeasurementEntity = withContext(Dispatchers.IO) {
        val session = getOrCreateSession(radio.operatorName)
        val entity = repository.saveRadioMeasurement(session.sessionId, radio)
        _liveEpisodeCount.value = _liveEpisodeCount.value + 1
        entity
    }

    /**
     * Records a connectivity probe, evaluating against candidate radio snapshots
     * within the ±5-second window for pairing.
     */
    suspend fun recordConnectivityProbe(
        probe: ConnectivityResult,
        serverHealth: String? = null
    ): ConnectivityProbeEntity = withContext(Dispatchers.IO) {
        val session = getOrCreateSession()
        repository.saveConnectivityProbe(session.sessionId, probe, serverHealth)
    }

    /**
     * Records a coordinated measurement episode: a radio observation paired with
     * a connectivity probe result.
     */
    suspend fun recordEpisode(
        radio: RadioObservation,
        probe: ConnectivityResult?,
        serverHealth: String? = null
    ): Pair<RadioMeasurementEntity, ConnectivityProbeEntity?> = withContext(Dispatchers.IO) {
        val session = getOrCreateSession(radio.operatorName)
        val result = repository.saveEpisode(session.sessionId, radio, probe, serverHealth)
        _liveEpisodeCount.value = _liveEpisodeCount.value + 1
        result
    }

    suspend fun getActiveSessionStats(): SessionStats? = withContext(Dispatchers.IO) {
        val current = _activeSession.value ?: return@withContext null
        repository.getSessionStats(current.sessionId)
    }

    private suspend fun getOrCreateSession(operatorName: String? = null): SurveySessionEntity {
        val current = _activeSession.value
        if (current != null) return current
        return startSurvey(notes = "Automatic ad-hoc survey", operatorName = operatorName)
    }
}
