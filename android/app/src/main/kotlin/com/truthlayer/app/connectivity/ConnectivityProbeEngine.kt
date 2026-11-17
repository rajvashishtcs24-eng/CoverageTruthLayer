package com.truthlayer.app.connectivity

import android.content.Context
import com.truthlayer.app.domain.model.ConnectivityResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ProbeBatchSummary(
    val attempts: List<ConnectivityResult>,
    val totalAttempts: Int,
    val successfulAttempts: Int,
    val failedAttempts: Int,
    val successRate: Double,
    val medianHttpLatencyMs: Long?,
    val medianTotalElapsedMs: Long?,
    val failureStages: List<String>,
    val transportStatus: TransportStatus
)

class ConnectivityProbeEngine(
    private val context: Context,
    var baseProbeUrl: String = "https://connectivitycheck.gstatic.com/generate_204"
) {
    val transportValidator = TransportValidator(context)
    val budgetManager = ProbeBudgetManager(context)

    private val baseHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(false)
        .build()

    /**
     * Executes a single staged HTTPS probe.
     */
    suspend fun executeSingleProbe(
        targetUrl: String = baseProbeUrl,
        measureThroughput: Boolean = false,
        throughputEndpoint: String? = null
    ): ConnectivityResult = withContext(Dispatchers.IO) {
        val transport = transportValidator.evaluateTransport()
        val budget = budgetManager.evaluateBudget()

        if (!budget.canProbe) {
            return@withContext ConnectivityResult(
                targetUrl = targetUrl,
                success = false,
                failureStage = "BUDGET_EXCEEDED",
                errorDetail = budget.reasonBlocked,
                activeTransport = transport.activeTransport,
                isCellularTransport = transport.isCellular,
                timestampMs = System.currentTimeMillis()
            )
        }

        val eventListener = StagedEventListener()
        val client = baseHttpClient.newBuilder()
            .eventListener(eventListener)
            .build()

        val request = Request.Builder()
            .url(targetUrl)
            .header("Cache-Control", "no-cache")
            .build()

        val startMonotonicNanos = System.nanoTime()
        val nowMs = System.currentTimeMillis()

        try {
            client.newCall(request).execute().use { response ->
                val elapsedMs = (System.nanoTime() - startMonotonicNanos) / 1_000_000L
                val bodyBytes = response.body?.bytes()?.size?.toLong() ?: 0L
                val isSuccess = response.code in 200..299

                var throughputResult: ThroughputResult? = null
                if (isSuccess && measureThroughput && throughputEndpoint != null) {
                    throughputResult = ThroughputTester.executeCappedDownload(client, throughputEndpoint)
                }

                val totalBytesTransferred = bodyBytes + (throughputResult?.bytesTransferred ?: 0L)
                budgetManager.recordProbe(totalBytesTransferred)

                ConnectivityResult(
                    targetUrl = targetUrl,
                    dnsDurationMs = eventListener.dnsDurationMs,
                    tcpDurationMs = eventListener.tcpDurationMs,
                    tlsDurationMs = eventListener.tlsDurationMs,
                    httpResponseMs = eventListener.httpResponseMs,
                    bodyTransferMs = eventListener.bodyTransferMs,
                    totalDurationMs = elapsedMs,
                    httpStatusCode = response.code,
                    transferSizeBytes = totalBytesTransferred,
                    throughputKbps = throughputResult?.throughputKbps,
                    success = isSuccess,
                    failureStage = if (isSuccess) "NONE" else "HTTP",
                    errorDetail = if (isSuccess) null else "HTTP status ${response.code}",
                    activeTransport = transport.activeTransport,
                    isCellularTransport = transport.isCellular,
                    serverHealthAtProbe = if (isSuccess) "HEALTHY" else "DEGRADED",
                    timestampMs = nowMs
                )
            }
        } catch (e: IOException) {
            val elapsedMs = (System.nanoTime() - startMonotonicNanos) / 1_000_000L
            val stage = eventListener.failureStage.takeIf { it != "NONE" } ?: determineFailureFallback(eventListener)

            budgetManager.recordProbe(0L)

            ConnectivityResult(
                targetUrl = targetUrl,
                dnsDurationMs = eventListener.dnsDurationMs,
                tcpDurationMs = eventListener.tcpDurationMs,
                tlsDurationMs = eventListener.tlsDurationMs,
                httpResponseMs = eventListener.httpResponseMs,
                bodyTransferMs = eventListener.bodyTransferMs,
                totalDurationMs = elapsedMs,
                httpStatusCode = null,
                transferSizeBytes = 0L,
                throughputKbps = null,
                success = false,
                failureStage = stage,
                errorDetail = e.message ?: e.javaClass.simpleName,
                activeTransport = transport.activeTransport,
                isCellularTransport = transport.isCellular,
                serverHealthAtProbe = "UNREACHABLE",
                timestampMs = nowMs
            )
        }
    }

    /**
     * Executes three controlled probe attempts and calculates summary statistics (success rate, median latency).
     */
    suspend fun executeControlledBatch(
        targetUrl: String = baseProbeUrl,
        attemptsCount: Int = 3,
        pauseBetweenAttemptsMs: Long = 1000L
    ): ProbeBatchSummary = withContext(Dispatchers.IO) {
        val results = mutableListOf<ConnectivityResult>()
        val transport = transportValidator.evaluateTransport()

        for (i in 1..attemptsCount) {
            val res = executeSingleProbe(targetUrl = targetUrl)
            results.add(res)
            if (i < attemptsCount) {
                delay(pauseBetweenAttemptsMs)
            }
        }

        val total = results.size
        val successful = results.count { it.success }
        val failed = total - successful
        val successRate = if (total > 0) successful.toDouble() / total else 0.0

        val httpLatencies = results.mapNotNull { it.httpResponseMs }
        val medianHttp = if (httpLatencies.isNotEmpty()) {
            val sorted = httpLatencies.sorted()
            sorted[sorted.size / 2]
        } else null

        val totalElapsed = results.map { it.totalDurationMs }.sorted()
        val medianElapsed = if (totalElapsed.isNotEmpty()) totalElapsed[totalElapsed.size / 2] else null

        val failureStages = results.filter { !it.success }.map { it.failureStage }.distinct()

        ProbeBatchSummary(
            attempts = results,
            totalAttempts = total,
            successfulAttempts = successful,
            failedAttempts = failed,
            successRate = successRate,
            medianHttpLatencyMs = medianHttp,
            medianTotalElapsedMs = medianElapsed,
            failureStages = failureStages,
            transportStatus = transport
        )
    }

    private fun determineFailureFallback(listener: StagedEventListener): String {
        return when {
            listener.dnsDurationMs == null -> "DNS"
            listener.tcpDurationMs == null -> "TCP"
            listener.tlsDurationMs == null -> "TLS"
            listener.httpResponseMs == null -> "HTTP"
            else -> "TRANSFER"
        }
    }
}
