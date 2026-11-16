package com.truthlayer.app.connectivity

import okhttp3.Call
import okhttp3.EventListener
import java.net.InetSocketAddress
import java.net.Proxy

class StagedEventListener : EventListener() {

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

    override fun dnsStart(call: Call, domainName: String) {
        dnsStartNanos = System.nanoTime()
    }

    override fun dnsEnd(call: Call, domainName: String, inetAddressList: List<java.net.InetAddress>) {
        dnsStartNanos?.let { start ->
            dnsDurationMs = (System.nanoTime() - start) / 1_000_000
        }
    }

    override fun connectStart(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy) {
        connectStartNanos = System.nanoTime()
    }

    override fun connectEnd(call: Call, inetSocketAddress: InetSocketAddress, proxy: Proxy, protocol: okhttp3.Protocol?) {
        connectStartNanos?.let { start ->
            tcpDurationMs = (System.nanoTime() - start) / 1_000_000
        }
    }

    override fun secureConnectStart(call: Call) {
        tlsStartNanos = System.nanoTime()
    }

    override fun secureConnectEnd(call: Call, handshake: okhttp3.Handshake?) {
        tlsStartNanos?.let { start ->
            tlsDurationMs = (System.nanoTime() - start) / 1_000_000
        }
    }

    override fun requestHeadersEnd(call: Call, request: okhttp3.Request) {
        requestHeadersEndNanos = System.nanoTime()
    }

    override fun responseHeadersStart(call: Call) {
        requestHeadersEndNanos?.let { start ->
            httpResponseMs = (System.nanoTime() - start) / 1_000_000
        }
    }
}
