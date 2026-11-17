package com.truthlayer.app.connectivity

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

data class ThroughputResult(
    val endpoint: String,
    val bytesTransferred: Long,
    val durationMs: Long,
    val throughputKbps: Double?,
    val success: Boolean,
    val errorDetail: String? = null
)

object ThroughputTester {

    /**
     * Calculates throughput in kilobits per second (kbps).
     * Strictly returns null if transferred bytes is 0 (e.g. HTTP 204 response).
     */
    fun calculateThroughputKbps(bytes: Long, durationMs: Long): Double? {
        if (bytes <= 0L || durationMs <= 0L) return null
        val bits = bytes * 8.0
        val durationSeconds = durationMs / 1000.0
        return (bits / durationSeconds) / 1000.0 // kbps
    }

    suspend fun executeCappedDownload(
        client: OkHttpClient,
        endpointUrl: String,
        maxBytesToRead: Long = 100 * 1024L // 100 KB cap to preserve mobile data
    ): ThroughputResult = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url(endpointUrl)
            .header("Cache-Control", "no-cache")
            .build()

        val startMonotonicNanos = System.nanoTime()
        var totalBytesRead = 0L

        try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val durationMs = (System.nanoTime() - startMonotonicNanos) / 1_000_000L
                    return@withContext ThroughputResult(
                        endpoint = endpointUrl,
                        bytesTransferred = 0L,
                        durationMs = durationMs,
                        throughputKbps = null,
                        success = false,
                        errorDetail = "HTTP ${response.code} ${response.message}"
                    )
                }

                val body = response.body ?: return@withContext ThroughputResult(
                    endpoint = endpointUrl,
                    bytesTransferred = 0L,
                    durationMs = 0L,
                    throughputKbps = null,
                    success = false,
                    errorDetail = "Empty response body"
                )

                val buffer = ByteArray(8192)
                body.byteStream().use { input ->
                    while (totalBytesRead < maxBytesToRead) {
                        val toRead = minOf(buffer.size.toLong(), maxBytesToRead - totalBytesRead).toInt()
                        val read = input.read(buffer, 0, toRead)
                        if (read == -1) break
                        totalBytesRead += read
                    }
                }

                val durationMs = maxOf(1L, (System.nanoTime() - startMonotonicNanos) / 1_000_000L)
                val throughput = calculateThroughputKbps(totalBytesRead, durationMs)

                ThroughputResult(
                    endpoint = endpointUrl,
                    bytesTransferred = totalBytesRead,
                    durationMs = durationMs,
                    throughputKbps = throughput,
                    success = totalBytesRead > 0,
                    errorDetail = null
                )
            }
        } catch (e: IOException) {
            val durationMs = (System.nanoTime() - startMonotonicNanos) / 1_000_000L
            ThroughputResult(
                endpoint = endpointUrl,
                bytesTransferred = totalBytesRead,
                durationMs = durationMs,
                throughputKbps = null,
                success = false,
                errorDetail = e.message ?: e.javaClass.simpleName
            )
        }
    }
}
