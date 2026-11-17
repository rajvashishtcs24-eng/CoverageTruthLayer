package com.truthlayer.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truthlayer.app.connectivity.ProbeBatchSummary
import com.truthlayer.app.connectivity.ThroughputResult
import com.truthlayer.app.connectivity.ThroughputTester
import com.truthlayer.app.di.ServiceLocator
import com.truthlayer.app.domain.model.ConnectivityResult
import com.truthlayer.app.ui.theme.*
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ConnectivityScreen() {
    val coroutineScope = rememberCoroutineScope()
    val probeEngine = ServiceLocator.probeEngine

    var isProbing by remember { mutableStateOf(false) }
    var currentAttemptIndex by remember { mutableStateOf(0) }
    var batchSummary by remember { mutableStateOf<ProbeBatchSummary?>(null) }
    var throughputResult by remember { mutableStateOf<ThroughputResult?>(null) }
    var isTestingThroughput by remember { mutableStateOf(false) }

    val transport = probeEngine?.transportValidator?.evaluateTransport()
    val budget = probeEngine?.budgetManager?.evaluateBudget()

    fun runConnectivityTest() {
        if (probeEngine == null || isProbing) return
        isProbing = true
        currentAttemptIndex = 1
        batchSummary = null

        coroutineScope.launch {
            val summary = probeEngine.executeControlledBatch(
                attemptsCount = 3,
                pauseBetweenAttemptsMs = 800L
            )
            batchSummary = summary
            isProbing = false
            currentAttemptIndex = 0
        }
    }

    fun runThroughputTest() {
        if (isTestingThroughput) return
        isTestingThroughput = true
        throughputResult = null

        coroutineScope.launch {
            val client = OkHttpClient()
            // Controlled small sample target
            val result = ThroughputTester.executeCappedDownload(
                client = client,
                endpointUrl = "https://www.google.com/robots.txt", // Capped small asset (~7KB)
                maxBytesToRead = 50 * 1024L
            )
            throughputResult = result
            isTestingThroughput = false
        }
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Transport & Cellular Validation Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Active Transport", fontSize = 13.sp, color = TruthMuted)
                    Box(
                        modifier = Modifier
                            .background(
                                if (transport?.isCellular == true) TruthGreen.copy(alpha = 0.2f) else TruthYellow.copy(alpha = 0.2f),
                                RoundedCornerShape(4.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = transport?.activeTransport ?: "UNKNOWN",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (transport?.isCellular == true) TruthGreen else TruthYellow
                        )
                    }
                }

                if (transport?.warningMessage != null) {
                    Text(
                        text = "⚠️ " + transport.warningMessage,
                        fontSize = 12.sp,
                        color = TruthYellow
                    )
                }
            }
        }

        // Action Button: TEST CONNECTIVITY
        Button(
            onClick = { runConnectivityTest() },
            enabled = !isProbing && (budget?.canProbe != false),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
            colors = ButtonDefaults.buttonColors(containerColor = TruthAccent),
            shape = RoundedCornerShape(8.dp)
        ) {
            if (isProbing) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = TruthDarkBg, strokeWidth = 2.dp)
                    Text("Running 3-Probe Cycle...", color = TruthDarkBg, fontWeight = FontWeight.Bold)
                }
            } else {
                Text("TEST CONNECTIVITY (3 ATTEMPTS)", color = TruthDarkBg, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
        }

        // Summary Card (Calculated across the 3 attempts)
        AnimatedVisibility(visible = batchSummary != null) {
            batchSummary?.let { summary ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = TruthCardBg),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "📊 3-Probe Summary Statistics",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            MetricSummaryBox("Success Rate", "${(summary.successRate * 100).toInt()}%", if (summary.successRate >= 0.66) TruthGreen else TruthRed)
                            MetricSummaryBox("Median TTFB", summary.medianHttpLatencyMs?.let { "${it}ms" } ?: "N/A", TruthAccent)
                            MetricSummaryBox("Median Total", summary.medianTotalElapsedMs?.let { "${it}ms" } ?: "N/A", TruthAccent)
                        }

                        HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Failures:", fontSize = 12.sp, color = TruthMuted)
                            Text(
                                text = "${summary.failedAttempts} / ${summary.totalAttempts}" +
                                        if (summary.failureStages.isNotEmpty()) " (${summary.failureStages.joinToString()})" else " (None)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (summary.failedAttempts > 0) TruthRed else TruthGreen
                            )
                        }
                    }
                }
            }
        }

        // Detailed Breakdown per Attempt
        AnimatedVisibility(visible = batchSummary != null) {
            batchSummary?.let { summary ->
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "🔬 Staged Latency Breakdown",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )

                    summary.attempts.forEachIndexed { index, attempt ->
                        AttemptDetailCard(attemptNumber = index + 1, result = attempt)
                    }
                }
            }
        }

        // Controlled Throughput Test Section
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "⚡ Controlled Small Throughput Test",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Measures data transfer rate over a capped download (max 50 KB). 204 probes never fabricate throughput.",
                    fontSize = 12.sp,
                    color = TruthMuted
                )

                Button(
                    onClick = { runThroughputTest() },
                    enabled = !isTestingThroughput && !isProbing,
                    colors = ButtonDefaults.buttonColors(containerColor = TruthCardBg),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    if (isTestingThroughput) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = TruthAccent, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Measuring...", color = TruthAccent, fontSize = 12.sp)
                    } else {
                        Text("Run Throughput Test", color = TruthAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                throughputResult?.let { tp ->
                    HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Transferred:", fontSize = 12.sp, color = TruthMuted)
                        Text("${tp.bytesTransferred} bytes in ${tp.durationMs}ms", fontSize = 12.sp, color = Color.White)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Calculated Throughput:", fontSize = 12.sp, color = TruthMuted)
                        Text(
                            text = tp.throughputKbps?.let { String.format(Locale.US, "%.1f kbps", it) } ?: "N/A",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TruthGreen
                        )
                    }
                }
            }
        }

        // Battery & Data Budget Safeguards Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("🔋 Budget & Safeguard Discipline", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Daily Probes:", fontSize = 12.sp, color = TruthMuted)
                    Text("${budget?.probesToday ?: 0} / ${budget?.maxProbesPerDay ?: 200}", fontSize = 12.sp, color = Color.White)
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Battery Status:", fontSize = 12.sp, color = TruthMuted)
                    Text(
                        text = "${budget?.batteryLevel ?: 0}% | ${budget?.batteryTemperatureC ?: 0f}°C (Normal)",
                        fontSize = 12.sp,
                        color = if (budget?.isBatteryLow == true) TruthRed else TruthGreen
                    )
                }
            }
        }
    }
}

@Composable
fun AttemptDetailCard(attemptNumber: Int, result: ConnectivityResult) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = TruthDarkBg),
        shape = RoundedCornerShape(6.dp)
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Attempt #$attemptNumber", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Color.White)
                Text(
                    text = if (result.success) "SUCCESS (HTTP ${result.httpStatusCode ?: 204})" else "FAILED (${result.failureStage})",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (result.success) TruthGreen else TruthRed
                )
            }

            HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("DNS Resolution:", fontSize = 11.sp, color = TruthMuted)
                Text(result.dnsDurationMs?.let { "${it}ms" } ?: "N/A", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("TCP Handshake:", fontSize = 11.sp, color = TruthMuted)
                Text(result.tcpDurationMs?.let { "${it}ms" } ?: "N/A", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("TLS Negotiation:", fontSize = 11.sp, color = TruthMuted)
                Text(result.tlsDurationMs?.let { "${it}ms" } ?: "N/A", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("HTTP TTFB:", fontSize = 11.sp, color = TruthMuted)
                Text(result.httpResponseMs?.let { "${it}ms" } ?: "N/A", fontSize = 11.sp, fontFamily = FontFamily.Monospace, color = Color.White)
            }
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Total Monotonic Elapsed:", fontSize = 11.sp, color = TruthMuted)
                Text("${result.totalDurationMs}ms", fontSize = 11.sp, fontFamily = FontFamily.Monospace, fontWeight = FontWeight.Bold, color = TruthAccent)
            }

            if (result.errorDetail != null) {
                Text("Error: ${result.errorDetail}", fontSize = 10.sp, color = TruthRed)
            }
        }
    }
}

@Composable
fun MetricSummaryBox(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = color)
        Text(label, fontSize = 11.sp, color = TruthMuted)
    }
}
