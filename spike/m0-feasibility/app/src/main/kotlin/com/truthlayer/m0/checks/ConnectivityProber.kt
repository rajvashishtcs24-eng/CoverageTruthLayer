package com.truthlayer.m0.checks

import com.truthlayer.m0.data.ConnectivityProbeResult
import okhttp3.*
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * M0 Spike: Tests HTTPS connectivity with per-stage timing.
 *
 * Uses OkHttp's EventListener to capture:
 * - DNS resolution time
 * - TCP connection time
 * - TLS handshake time
 * - HTTP response time (headers received)
 * - Transfer size
 *
 * Target URL is configurable. For M0, uses a reliable public endpoint.
 * In production, this will point to our own measurement server.
 */
class ConnectivityProber {

    companion object {
        // Using connectivitycheck.gstatic.com is acceptable for the spike only.
        // Our own /api/v1/health endpoint will be used in production.
        const val DEFAULT_PROBE_URL = "https://connectivitycheck.gstatic.com/generate_204"
        const val TIMEOUT_SECONDS = 10L
    }

    fun probe(targetUrl: String = DEFAULT_PROBE_URL): ConnectivityProbeResult {
        val timings = ProbeTiming()

        val client = OkHttpClient.Builder()
            .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .eventListener(timings)
            .build()

        val request = Request.Builder()
            .url(targetUrl)
            .header("User-Agent", "CoverageTruthLayer-M0-Spike/0.1")
            .get()
            .build()

        return try {
            val response = client.newCall(request).execute()
            val body = response.body?.bytes()
            response.close()

            ConnectivityProbeResult(
                targetUrl = targetUrl,
                dnsDurationMs = timings.dnsDurationMs,
                tcpDurationMs = timings.tcpDurationMs,
                tlsDurationMs = timings.tlsDurationMs,
                httpResponseMs = timings.httpResponseMs,
                transferSizeBytes = body?.size?.toLong(),
                httpStatusCode = response.code,
                overallSuccess = response.isSuccessful || response.code == 204,
                failureStage = null,
                error = null
            )
        } catch (e: IOException) {
            // Classify failure stage from timing state
            val failureStage = when {
                timings.dnsDurationMs == null -> "DNS"
                timings.tcpDurationMs == null -> "TCP"
                timings.tlsDurationMs == null -> "TLS"
                else -> "HTTP"
            }
            ConnectivityProbeResult(
                targetUrl = targetUrl,
                dnsDurationMs = timings.dnsDurationMs,
                tcpDurationMs = timings.tcpDurationMs,
                tlsDurationMs = timings.tlsDurationMs,
                httpResponseMs = null,
                transferSizeBytes = null,
                httpStatusCode = null,
                overallSuccess = false,
                failureStage = failureStage,
                error = e.message
            )
        } finally {
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
        }
    }

    private class ProbeTiming : EventListener() {
        var dnsStart: Long = 0
        var dnsDurationMs: Long? = null

        var tcpStart: Long = 0
        var tcpDurationMs: Long? = null

        var tlsStart: Long = 0
        var tlsDurationMs: Long? = null

        var httpStart: Long = 0
        var httpResponseMs: Long? = null

        override fun dnsStart(call: Call, domainName: String) {
            dnsStart = System.currentTimeMillis()
        }

        override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
            dnsDurationMs = System.currentTimeMillis() - dnsStart
        }

        override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
            tcpStart = System.currentTimeMillis()
        }

        override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: Protocol?) {
            tcpDurationMs = System.currentTimeMillis() - tcpStart
        }

        override fun secureConnectStart(call: Call) {
            tlsStart = System.currentTimeMillis()
        }

        override fun secureConnectEnd(call: Call, handshake: Handshake?) {
            tlsDurationMs = System.currentTimeMillis() - tlsStart
        }

        override fun requestHeadersStart(call: Call) {
            httpStart = System.currentTimeMillis()
        }

        override fun responseHeadersEnd(call: Call, response: Response) {
            httpResponseMs = System.currentTimeMillis() - httpStart
        }
    }
}
