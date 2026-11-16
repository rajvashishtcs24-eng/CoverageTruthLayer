package com.truthlayer.app.connectivity

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.truthlayer.app.domain.model.ConnectivityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

class ConnectivityProbeEngine(private val context: Context) {

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    fun isCellularTransport(): Boolean {
        val cm = connectivityManager ?: return false
        val activeNetwork = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    }

    suspend fun executeProbe(
        targetUrl: String = "https://connectivitycheck.gstatic.com/generate_204"
    ): ConnectivityResult = withContext(Dispatchers.IO) {
        val isCellular = isCellularTransport()
        val eventListener = StagedEventListener()

        val client = OkHttpClient.Builder()
            .eventListener(eventListener)
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .followRedirects(false)
            .build()

        val request = Request.Builder()
            .url(targetUrl)
            .header("Cache-Control", "no-cache")
            .build()

        val startMonotonicNanos = System.nanoTime()
        val nowMs = System.currentTimeMillis()

        try {
            client.newCall(request).execute().use { response ->
                val elapsedMs = (System.nanoTime() - startMonotonicNanos) / 1_000_000
                val bodyBytes = response.body?.bytes()?.size?.toLong() ?: 0L

                val isSuccess = response.code in 200..299

                ConnectivityResult(
                    targetUrl = targetUrl,
                    dnsDurationMs = eventListener.dnsDurationMs,
                    tcpDurationMs = eventListener.tcpDurationMs,
                    tlsDurationMs = eventListener.tlsDurationMs,
                    httpResponseMs = eventListener.httpResponseMs,
                    totalDurationMs = elapsedMs,
                    httpStatusCode = response.code,
                    transferSizeBytes = bodyBytes,
                    success = isSuccess,
                    failureStage = if (isSuccess) "NONE" else "HTTP",
                    isCellularTransport = isCellular,
                    timestampMs = nowMs
                )
            }
        } catch (e: IOException) {
            val elapsedMs = (System.nanoTime() - startMonotonicNanos) / 1_000_000
            val stage = determineFailureStage(eventListener)

            ConnectivityResult(
                targetUrl = targetUrl,
                dnsDurationMs = eventListener.dnsDurationMs,
                tcpDurationMs = eventListener.tcpDurationMs,
                tlsDurationMs = eventListener.tlsDurationMs,
                httpResponseMs = eventListener.httpResponseMs,
                totalDurationMs = elapsedMs,
                httpStatusCode = null,
                transferSizeBytes = 0L,
                success = false,
                failureStage = stage,
                errorDetail = e.message ?: e.javaClass.simpleName,
                isCellularTransport = isCellular,
                timestampMs = nowMs
            )
        }
    }

    private fun determineFailureStage(listener: StagedEventListener): String {
        return when {
            listener.dnsDurationMs == null -> "DNS"
            listener.tcpDurationMs == null -> "TCP"
            listener.tlsDurationMs == null -> "TLS"
            listener.httpResponseMs == null -> "HTTP"
            else -> "TRANSFER"
        }
    }
}
