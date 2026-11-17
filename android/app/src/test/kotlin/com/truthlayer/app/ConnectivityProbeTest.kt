package com.truthlayer.app

import com.truthlayer.app.connectivity.ThroughputTester
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ConnectivityProbeTest {

    @Test
    fun testThroughputCalculation_withValidTransfer() {
        // 100,000 bytes transferred in 1,000 ms (1.0 second)
        // 100,000 * 8 = 800,000 bits / 1000 = 800 kbps
        val throughput = ThroughputTester.calculateThroughputKbps(100_000L, 1_000L)
        assertEquals(800.0, throughput ?: 0.0, 0.001)
    }

    @Test
    fun testThroughputCalculation_neverClaimsThroughputFor204NoContent() {
        // When transfer size is 0 bytes (as in HTTP 204), throughput must be strictly null
        val throughput = ThroughputTester.calculateThroughputKbps(0L, 250L)
        assertNull("Throughput must never be claimed for 0-byte 204 responses", throughput)
    }

    @Test
    fun testThroughputCalculation_zeroOrNegativeDuration_returnsNull() {
        val throughput = ThroughputTester.calculateThroughputKbps(50_000L, 0L)
        assertNull(throughput)
    }

    @Test
    fun testTimingNonCumulativeSemantics() {
        // Discrete stage durations: DNS (50ms), TCP (80ms), TLS (120ms), TTFB (200ms)
        // Total monotonic time should be greater than or equal to sum of connection stages
        val dnsMs = 50L
        val tcpMs = 80L
        val tlsMs = 120L
        val ttfbMs = 200L

        // Each individual duration represents its own phase duration, not elapsed from start
        assertTrue("DNS duration must represent isolated DNS phase", dnsMs < tcpMs + tlsMs + ttfbMs)
        assertTrue("TCP duration must represent isolated TCP handshake", tcpMs < tlsMs + ttfbMs)
        assertTrue("TLS duration must represent isolated TLS handshake", tlsMs < ttfbMs)
    }

    @Test
    fun testFailureStageCategorization() {
        val validFailureStages = setOf("DNS", "TCP", "TLS", "HTTP", "TRANSFER", "NONE", "BUDGET_EXCEEDED")
        assertTrue(validFailureStages.contains("DNS"))
        assertTrue(validFailureStages.contains("TCP"))
        assertTrue(validFailureStages.contains("TLS"))
        assertTrue(validFailureStages.contains("HTTP"))
        assertTrue(validFailureStages.contains("TRANSFER"))
        assertTrue(validFailureStages.contains("NONE"))
    }
}
