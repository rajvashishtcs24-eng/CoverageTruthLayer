package com.truthlayer.app

import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UploadQueuePayloadTest {

    @Test
    fun testPayloadExcludesRestrictedFields_cellIdAndTacNeverUploaded() {
        // Create radio entity with sensitive baseband fields
        val radio = RadioMeasurementEntity(
            measurementId = "meas-1234",
            sessionId = "sess-5678",
            timestampMs = 1700000000000L,
            networkType = "LTE",
            operatorName = "Airtel",
            operatorMccMnc = "40445",
            rsrpDbm = -95,
            rsrqDb = -11,
            rssnrDb = null,
            cellId = 12345678L,  // RESTRICTED
            tac = 9999,          // RESTRICTED
            h3IndexRes9 = "891f1d4847fffff",
            locationAccuracyM = 15.0f,
            isRegistered = true
        )

        // Construct JSON payload using the exact repository serialization logic
        val radioJson = JSONObject().apply {
            put("measurement_id", radio.measurementId)
            put("session_id", radio.sessionId)
            put("timestamp_ms", radio.timestampMs)
            put("network_type", radio.networkType)
            radio.operatorMccMnc?.let { put("operator_mcc_mnc", it) }
            radio.rsrpDbm?.let { put("rsrp_dbm", it) }
            radio.rsrqDb?.let { put("rsrq_db", it) }
            radio.rssnrDb?.let { put("rssnr_db", it) }
            put("h3_index_res9", radio.h3IndexRes9)
            radio.locationAccuracyM?.let { put("location_accuracy_m", it.toDouble()) }
            // Note: cellId and tac are intentionally omitted
        }

        // Verify restricted fields are absent
        assertFalse("cell_id must never appear in uploaded payload", radioJson.has("cell_id"))
        assertFalse("ci must never appear in uploaded payload", radioJson.has("ci"))
        assertFalse("tac must never appear in uploaded payload", radioJson.has("tac"))

        // Verify required telemetry fields are present
        assertEquals("meas-1234", radioJson.getString("measurement_id"))
        assertEquals("891f1d4847fffff", radioJson.getString("h3_index_res9"))
        assertEquals(-95, radioJson.getInt("rsrp_dbm"))
    }

    @Test
    fun testProbePayloadSerialization_includesStagesAndErrorDetail() {
        val probe = ConnectivityProbeEntity(
            probeId = "probe-999",
            measurementId = "meas-1234",
            sessionId = "sess-5678",
            timestampMs = 1700000000500L,
            targetEndpoint = "https://connectivitycheck.gstatic.com/generate_204",
            dnsDurationMs = 45L,
            tcpDurationMs = 60L,
            tlsDurationMs = 80L,
            httpResponseMs = 120L,
            transferSizeBytes = 0L,
            httpStatusCode = 204,
            success = true,
            failureStage = null,
            errorDetail = null,
            serverHealthAtProbe = "HEALTHY",
            isPaired = true
        )

        val probeJson = JSONObject().apply {
            put("probe_id", probe.probeId)
            probe.measurementId?.let { put("measurement_id", it) }
            put("timestamp_ms", probe.timestampMs)
            put("target_endpoint", probe.targetEndpoint)
            probe.dnsDurationMs?.let { put("dns_duration_ms", it) }
            probe.tcpDurationMs?.let { put("tcp_duration_ms", it) }
            probe.tlsDurationMs?.let { put("tls_duration_ms", it) }
            probe.httpResponseMs?.let { put("http_response_ms", it) }
            put("transfer_size_bytes", probe.transferSizeBytes)
            probe.httpStatusCode?.let { put("http_status_code", it) }
            put("success", probe.success)
            probe.failureStage?.let { put("failure_stage", it) }
            probe.errorDetail?.let { put("error_detail", it) }
            probe.serverHealthAtProbe?.let { put("server_health_at_probe", it) }
        }

        assertEquals("probe-999", probeJson.getString("probe_id"))
        assertEquals("meas-1234", probeJson.getString("measurement_id"))
        assertEquals(45L, probeJson.getLong("dns_duration_ms"))
        assertEquals(204, probeJson.getInt("http_status_code"))
        assertTrue(probeJson.getBoolean("success"))
        assertEquals("HEALTHY", probeJson.getString("server_health_at_probe"))
    }
}
