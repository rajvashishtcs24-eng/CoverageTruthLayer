package com.truthlayer.m0

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.truthlayer.m0.data.*

class MainActivity : ComponentActivity() {

    private val viewModel: SpikeViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { _ ->
        // After permissions, run the check
        viewModel.runFeasibilityCheck()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SpikeScreen(
                        viewModel = viewModel,
                        onRunCheck = {
                            permissionLauncher.launch(arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION,
                                Manifest.permission.READ_PHONE_STATE
                            ))
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun SpikeScreen(viewModel: SpikeViewModel, onRunCheck: () -> Unit) {
    val state by viewModel.state.collectAsState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Text(
            text = "M0 — Feasibility Spike",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
        Text(
            text = "Coverage Truth Layer",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        when (val s = state) {
            is SpikeState.Idle -> {
                Text("This spike verifies Android API availability on this device before main development begins.")
                Spacer(Modifier.height(8.dp))
                Text(
                    "Tests: TelephonyManager CellInfo · HTTPS probe stages · FusedLocation · Room DB · Battery",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(16.dp))
                Button(onClick = onRunCheck, modifier = Modifier.fillMaxWidth()) {
                    Text("Run Feasibility Check")
                }
            }

            is SpikeState.Running -> {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator()
                        Spacer(Modifier.height(16.dp))
                        Text("Running checks…")
                        Text(
                            "Location fix may take up to 60 seconds.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            is SpikeState.Complete -> {
                ReportScreen(s.report, onRunCheck)
            }

            is SpikeState.Error -> {
                Text("❌ Error: ${s.message}", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
                Button(onClick = onRunCheck, modifier = Modifier.fillMaxWidth()) {
                    Text("Retry")
                }
            }
        }
    }
}

@Composable
fun ReportScreen(report: FeasibilityReport, onRerun: () -> Unit) {
    Column {
        SectionHeader("📱 Device")
        MonoText("Model:    ${report.deviceModel}")
        MonoText("Android:  ${report.androidVersion} (${report.androidRelease})")
        MonoText("Carrier:  ${report.carrier ?: "unknown"}")
        MonoText("Time:     ${java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.getDefault()).format(java.util.Date(report.testTimestampMs))}")

        Spacer(Modifier.height(12.dp))
        SectionHeader("📡 Radio Measurements")
        report.radioCheck?.let { radio ->
            MonoText("Network:  ${radio.networkType}")
            MonoText("Operator: ${radio.operatorName ?: "unknown"}")
            MonoText("MCC-MNC:  ${radio.mccMnc ?: "unknown"}")
            MonoText("Registered: ${radio.isRegistered}")
            radio.cellInfoAgeMs?.let { MonoText("CellInfo age: ${it}ms") }
            if (radio.error != null) MonoText("⚠️ Error: ${radio.error}")
            Spacer(Modifier.height(4.dp))
            radio.metrics.forEach { metric ->
                val icon = when (metric.status) {
                    MetricStatus.AVAILABLE -> "✅"
                    MetricStatus.UNAVAILABLE -> "❌"
                    MetricStatus.SENTINEL_VALUE -> "⚠️"
                    MetricStatus.PERMISSION_DENIED -> "🔒"
                    MetricStatus.EXCEPTION -> "💥"
                }
                MonoText("$icon ${metric.metricName}: ${metric.value ?: "N/A"}")
                if (metric.notes.isNotEmpty()) {
                    MonoText("   ${metric.notes}", small = true)
                }
            }
        } ?: MonoText("❌ Radio check not completed")

        Spacer(Modifier.height(12.dp))
        SectionHeader("🌐 Connectivity Probe")
        report.connectivityProbe?.let { probe ->
            MonoText("Target:   ${probe.targetUrl}")
            MonoText("Success:  ${if (probe.overallSuccess) "✅ YES" else "❌ NO (${probe.failureStage})"}")
            MonoText("DNS:      ${probe.dnsDurationMs?.let { "${it}ms" } ?: "N/A"}")
            MonoText("TCP:      ${probe.tcpDurationMs?.let { "${it}ms" } ?: "N/A"}")
            MonoText("TLS:      ${probe.tlsDurationMs?.let { "${it}ms" } ?: "N/A"}")
            MonoText("HTTP:     ${probe.httpResponseMs?.let { "${it}ms" } ?: "N/A"}")
            MonoText("Status:   ${probe.httpStatusCode ?: "N/A"}")
            MonoText("Transfer: ${probe.transferSizeBytes?.let { "${it}B" } ?: "N/A"}")
            if (probe.error != null) MonoText("Error:    ${probe.error}")
        } ?: MonoText("❌ Probe not completed")

        Spacer(Modifier.height(12.dp))
        SectionHeader("📍 Location")
        report.locationResult?.let { loc ->
            if (loc.error != null) {
                MonoText("❌ ${loc.error}")
            } else {
                MonoText("Provider: ${loc.provider ?: "unknown"}")
                MonoText("Lat/Lon:  ${loc.latitudeApprox}, ${loc.longitudeApprox} (3dp)")
                MonoText("Accuracy: ${loc.accuracyM?.let { "%.1fm".format(it) } ?: "N/A"}")
                MonoText("Fix time: ${loc.fixTimeMs}ms")
            }
        } ?: MonoText("❌ Location check not completed")

        Spacer(Modifier.height(12.dp))
        SectionHeader("💾 Local Storage (Room DB)")
        report.storageResult?.let { st ->
            MonoText("Write: ${if (st.writeSucceeded) "✅ ${st.writeTimeMs}ms" else "❌ ${st.error}"}")
            MonoText("Read:  ${if (st.readSucceeded) "✅ ${st.readTimeMs}ms" else "❌ ${st.error}"}")
        } ?: MonoText("❌ Storage check not completed")

        Spacer(Modifier.height(12.dp))
        SectionHeader("🔋 Battery")
        report.batteryResult?.let { bat ->
            MonoText("Level:      ${bat.levelPercent?.let { "$it%" } ?: "unknown"}")
            MonoText("Charging:   ${bat.isCharging?.let { if (it) "YES" else "NO" } ?: "unknown"}")
            MonoText("Power save: ${bat.isPowerSaveMode?.let { if (it) "ACTIVE ⚠️" else "off" } ?: "unknown"}")
            MonoText("Temp:       ${bat.temperature?.let { "%.1f°C".format(it) } ?: "unknown"}")
        } ?: MonoText("❌ Battery check not completed")

        Spacer(Modifier.height(12.dp))
        SectionHeader("📋 Summary")
        MonoText(report.overallNotes)
        MonoText("→ Record these results in docs/m0-feasibility-report.md", small = true)

        Spacer(Modifier.height(16.dp))
        Button(onClick = onRerun, modifier = Modifier.fillMaxWidth()) {
            Text("Run Again")
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
fun SectionHeader(title: String) {
    Text(title, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleSmall)
    Spacer(Modifier.height(4.dp))
}

@Composable
fun MonoText(text: String, small: Boolean = false) {
    Text(
        text = text,
        fontFamily = FontFamily.Monospace,
        fontSize = if (small) 10.sp else 12.sp,
        lineHeight = if (small) 14.sp else 18.sp,
        color = if (small) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    )
}
