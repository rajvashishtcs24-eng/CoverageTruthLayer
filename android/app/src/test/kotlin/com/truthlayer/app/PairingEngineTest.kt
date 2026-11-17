package com.truthlayer.app

import com.truthlayer.app.domain.model.ConnectivityResult
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import com.truthlayer.app.survey.PairingEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PairingEngineTest {

    private fun createRadioEntity(
        id: String,
        timestampMs: Long
    ): RadioMeasurementEntity {
        return RadioMeasurementEntity(
            measurementId = id,
            sessionId = "session-1",
            timestampMs = timestampMs,
            networkType = "LTE",
            operatorName = "Airtel",
            operatorMccMnc = "40445",
            rsrpDbm = -95,
            rsrqDb = -11,
            rssnrDb = null,
            h3IndexRes9 = "891f1d4847fffff",
            locationAccuracyM = 12.5f,
            isRegistered = true
        )
    }

    private fun createProbeResult(
        timestampMs: Long,
        success: Boolean = true
    ): ConnectivityResult {
        return ConnectivityResult(
            timestampMs = timestampMs,
            targetUrl = "https://connectivitycheck.gstatic.com/generate_204",
            dnsDurationMs = 25L,
            tcpDurationMs = 35L,
            tlsDurationMs = 50L,
            httpResponseMs = 60L,
            transferSizeBytes = 0L,
            httpStatusCode = 204,
            success = success
        )
    }

    @Test
    fun testFindBestRadioCandidate_exactMatch_pairsSuccessfully() {
        val t0 = 1700000000000L
        val radio = createRadioEntity("radio-exact", t0)
        val candidates = listOf(radio)

        val result = PairingEngine.findBestRadioCandidate(t0, candidates)
        assertNotNull(result)
        assertEquals("radio-exact", result?.measurementId)
    }

    @Test
    fun testFindBestRadioCandidate_within5Seconds_pairsSuccessfully() {
        val t0 = 1700000000000L
        val radio = createRadioEntity("radio-2s-earlier", t0 - 2500L)
        val candidates = listOf(radio)

        val result = PairingEngine.findBestRadioCandidate(t0, candidates)
        assertNotNull(result)
        assertEquals("radio-2s-earlier", result?.measurementId)
    }

    @Test
    fun testFindBestRadioCandidate_exactBoundary5000ms_pairsSuccessfully() {
        val t0 = 1700000000000L
        val radio = createRadioEntity("radio-5s-boundary", t0 - 5000L)
        val candidates = listOf(radio)

        val result = PairingEngine.findBestRadioCandidate(t0, candidates)
        assertNotNull("Boundary of 5000ms must be included in pairing window", result)
        assertEquals("radio-5s-boundary", result?.measurementId)
    }

    @Test
    fun testFindBestRadioCandidate_justOutside5001ms_returnsNull() {
        val t0 = 1700000000000L
        val radio = createRadioEntity("radio-5001ms-too-old", t0 - 5001L)
        val candidates = listOf(radio)

        val result = PairingEngine.findBestRadioCandidate(t0, candidates)
        assertNull("5001ms delta exceeds 5000ms pairing window and must not pair", result)
    }

    @Test
    fun testFindBestRadioCandidate_multipleCandidates_selectsClosest() {
        val t0 = 1700000000000L
        val radio1 = createRadioEntity("radio-4s-earlier", t0 - 4000L)
        val radio2 = createRadioEntity("radio-1s-earlier", t0 - 1000L)
        val radio3 = createRadioEntity("radio-2s-later", t0 + 2000L)
        val candidates = listOf(radio1, radio2, radio3)

        val result = PairingEngine.findBestRadioCandidate(t0, candidates)
        assertNotNull(result)
        assertEquals("radio-1s-earlier", result?.measurementId)
    }

    @Test
    fun testFindBestRadioCandidate_emptyCandidates_returnsNull() {
        val result = PairingEngine.findBestRadioCandidate(1700000000000L, emptyList())
        assertNull(result)
    }

    @Test
    fun testPairProbe_whenPaired_setsMeasurementIdAndIsPairedTrue() {
        val t0 = 1700000000000L
        val radio = createRadioEntity("radio-matched", t0 - 1500L)
        val probe = createProbeResult(t0)

        val entity = PairingEngine.pairProbe(probe, "session-1", listOf(radio), "HEALTHY")

        assertTrue("isPaired must be true when radio snapshot is within window", entity.isPaired)
        assertEquals("radio-matched", entity.measurementId)
        assertEquals("session-1", entity.sessionId)
        assertEquals("HEALTHY", entity.serverHealthAtProbe)
        assertEquals(204, entity.httpStatusCode)
    }

    @Test
    fun testPairProbe_whenUnpaired_setsMeasurementIdNullAndIsPairedFalse() {
        val t0 = 1700000000000L
        val radio = createRadioEntity("radio-too-far", t0 - 15000L)
        val probe = createProbeResult(t0)

        val entity = PairingEngine.pairProbe(probe, "session-1", listOf(radio), "HEALTHY")

        assertFalse("isPaired must be false when radio snapshot is beyond 5s window", entity.isPaired)
        assertNull("measurementId must be null for unpaired probes", entity.measurementId)
        assertEquals("session-1", entity.sessionId)
    }
}
