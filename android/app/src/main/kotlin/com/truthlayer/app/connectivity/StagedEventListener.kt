package com.truthlayer.app.connectivity

import okhttp3.Call
import okhttp3.EventListener
import okhttp3.Handshake
import okhttp3.HttpUrl
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy

/**
 * Custom OkHttp EventListener that accurately isolates the discrete timing of every connection phase.
 *
 * Distinguishes:
 * 1. Individual stage duration (e.g. DNS resolution time, TCP handshake time).
 * 2. Time elapsed from request headers sent to first response header byte received (TTFB).
 * 3. Total monotonic call duration.
 *
 * Never leaks cumulative elapsed time into individual stage durations.
 */
class StagedEventListener : EventListener() {

    // Monotonic reference timestamps (nanoseconds)
    private var callStartNanos: Long = 0L

    private var dnsStartNanos: Long? = null
    var dnsDurationMs: Long? = null
        private set

    private var connectStartNanos: Long? = null
    var tcpDurationMs: Long? = null
        private set

    private var tlsStartNanos: Long? = null
    var tlsDurationMs: Long? = null
        private set

    private var requestHeadersEndNanos: Long? = null
    var httpResponseMs: Long? = null
        private set

    private var responseBodyStartNanos: Long? = null
    var bodyTransferMs: Long? = null
        private set

    var totalCallDurationMs: Long? = null
        private set

    var failureStage: String = "NONE"
        private set

    var failureException: IOException? = null
        private set

    override fun callStart(call: Call) {
        callStartNanos = System.nanoTime()
    }

    override fun dnsStart(call: Call, domainName: String) {
        dnsStartNanos = System.nanoTime()
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<InetAddress>) {
        dnsStartNanos?.let { start ->
            dnsDurationMs = (System.nanoTime() - start) / 1_000_000L
        }
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        connectStartNanos = System.nanoTime()
    }

    override fun connectEnd(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?
    ) {
        connectStartNanos?.let { start ->
            tcpDurationMs = (System.nanoTime() - start) / 1_000_000L
        }
    }

    override fun connectFailed(
        call: Call,
        inetSocketAddress: InetSocketAddress,
        proxy: Proxy,
        protocol: Protocol?,
        ioe: IOException
    ) {
        failureException = ioe
        failureStage = if (tlsStartNanos != null && tlsDurationMs == null) "TLS" else "TCP"
    }

    override fun secureConnectStart(call: Call) {
        tlsStartNanos = System.nanoTime()
    }

    override fun secureConnectEnd(call: Call, handshake: Handshake?) {
        tlsStartNanos?.let { start ->
            tlsDurationMs = (System.nanoTime() - start) / 1_000_000L
        }
    }

    override fun requestHeadersEnd(call: Call, request: Request) {
        requestHeadersEndNanos = System.nanoTime()
    }

    override fun responseHeadersStart(call: Call) {
        requestHeadersEndNanos?.let { start ->
            httpResponseMs = (System.nanoTime() - start) / 1_000_000L
        }
    }

    override fun responseBodyStart(call: Call) {
        responseBodyStartNanos = System.nanoTime()
    }

    override fun responseBodyEnd(call: Call, byteCount: Long) {
        responseBodyStartNanos?.let { start ->
            bodyTransferMs = (System.nanoTime() - start) / 1_000_000L
        }
    }

    override fun callEnd(call: Call) {
        totalCallDurationMs = (System.nanoTime() - callStartNanos) / 1_000_000L
    }

    override fun callFailed(call: Call, ioe: IOException) {
        totalCallDurationMs = (System.nanoTime() - callStartNanos) / 1_000_000L
        failureException = ioe

        if (failureStage == "NONE") {
            failureStage = when {
                dnsStartNanos != null && dnsDurationMs == null -> "DNS"
                connectStartNanos != null && tcpDurationMs == null -> "TCP"
                tlsStartNanos != null && tlsDurationMs == null -> "TLS"
                requestHeadersEndNanos != null && httpResponseMs == null -> "HTTP"
                responseBodyStartNanos != null && bodyTransferMs == null -> "TRANSFER"
                else -> "UNKNOWN"
            }
        }
    }
}
