package com.truthlayer.app.survey

import com.truthlayer.app.domain.model.ConnectivityResult
import com.truthlayer.app.domain.model.RadioObservation
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import java.util.UUID
import kotlin.math.abs

/**
 * Pairing Engine for Phase 1 Coverage Truth Layer.
 *
 * Implements the approved architectural requirement:
 * - One measurement episode pairs a radio snapshot with a connectivity probe cycle.
 * - The pairing window is strictly ±5 seconds (5,000 ms).
 * - If multiple candidate radio measurements exist within the window, the one closest
 *   in time (|t_radio - t_probe|) is selected.
 * - If no radio measurement exists within ±5,000 ms, the probe is recorded as an
 *   un-paired observation (isPaired = false, measurementId = null).
 */
object PairingEngine {

    const val PAIRING_WINDOW_MS = 5000L

    /**
     * Finds the closest candidate radio measurement within ±5000 ms of the probe timestamp.
     * Returns null if no candidate falls within the window.
     */
    fun findBestRadioCandidate(
        probeTimestampMs: Long,
        candidateRadios: List<RadioMeasurementEntity>
    ): RadioMeasurementEntity? {
        if (candidateRadios.isEmpty()) return null

        var bestMatch: RadioMeasurementEntity? = null
        var minDelta = Long.MAX_VALUE

        for (candidate in candidateRadios) {
            val delta = abs(candidate.timestampMs - probeTimestampMs)
            if (delta <= PAIRING_WINDOW_MS && delta < minDelta) {
                minDelta = delta
                bestMatch = candidate
            }
        }

        return bestMatch
    }

    /**
     * Converts a raw [ConnectivityResult] into a [ConnectivityProbeEntity],
     * checking against the given candidate radio measurements for pairing.
     */
    fun pairProbe(
        probe: ConnectivityResult,
        sessionId: String,
        candidateRadios: List<RadioMeasurementEntity>,
        serverHealth: String? = null
    ): ConnectivityProbeEntity {
        val pairedRadio = findBestRadioCandidate(probe.timestampMs, candidateRadios)

        return ConnectivityProbeEntity(
            probeId = UUID.randomUUID().toString(),
            measurementId = pairedRadio?.measurementId,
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
            serverHealthAtProbe = serverHealth,
            isPaired = (pairedRadio != null),
            isUploaded = 0
        )
    }

    /**
     * Converts an in-memory [RadioObservation] to a persisted [RadioMeasurementEntity].
     */
    fun toRadioEntity(
        observation: RadioObservation,
        sessionId: String,
        measurementId: String = UUID.randomUUID().toString()
    ): RadioMeasurementEntity {
        return RadioMeasurementEntity(
            measurementId = measurementId,
            sessionId = sessionId,
            timestampMs = observation.timestampMs,
            networkType = observation.networkType,
            operatorName = observation.operatorName,
            operatorMccMnc = observation.operatorMccMnc,
            rsrpDbm = observation.rsrpDbm,
            rsrqDb = observation.rsrqDb,
            rssnrDb = observation.rssnrDb,
            ssRsrpDbm = observation.ssRsrpDbm,
            ssRsrqDb = observation.ssRsrqDb,
            ssSinrDb = observation.ssSinrDb,
            cellId = observation.cellId,
            tac = observation.tac,
            h3IndexRes9 = observation.h3IndexRes9,
            locationAccuracyM = observation.locationAccuracyM,
            isRegistered = observation.isRegistered,
            isUploaded = 0
        )
    }
}
