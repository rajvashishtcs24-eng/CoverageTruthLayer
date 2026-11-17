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
import com.truthlayer.app.di.ServiceLocator
import com.truthlayer.app.domain.model.NeighborCellSummary
import com.truthlayer.app.domain.model.RadioObservation
import com.truthlayer.app.ui.theme.*
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun LiveNetworkScreen(
    onRequestPermissions: () -> Unit = {}
) {
    val coroutineScope = rememberCoroutineScope()
    val radioEngine = ServiceLocator.radioEngine
    val locationClient = ServiceLocator.locationClient

    var observation by remember { mutableStateOf<RadioObservation?>(null) }
    var isRefreshing by remember { mutableStateOf(false) }
    var hasPermissions by remember { mutableStateOf(radioEngine?.hasPermissions() ?: false) }
    var locationAccuracy by remember { mutableStateOf<Float?>(null) }

    fun refreshRadio() {
        if (radioEngine == null || !radioEngine.hasPermissions()) {
            hasPermissions = false
            return
        }
        hasPermissions = true
        isRefreshing = true
        coroutineScope.launch {
            val loc = locationClient?.getLastKnownLocation()
            locationAccuracy = loc?.accuracy
            observation = radioEngine.collectObservation(
                locationAccuracyM = loc?.accuracy,
                forceRefresh = true
            )
            isRefreshing = false
        }
    }

    LaunchedEffect(Unit) {
        refreshRadio()
    }

    val scrollState = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Permission Banner
        if (!hasPermissions) {
            Card(
                colors = CardDefaults.cardColors(containerColor = TruthCardBg),
                shape = RoundedCornerShape(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "⚠️ Telephony Permissions Required",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = TruthYellow
                    )
                    Text(
                        text = "Access to Location and Phone State is mandatory on Android 9+ to read raw CellInfo, RSRP, and RSRQ.",
                        fontSize = 13.sp,
                        color = Color.White
                    )
                    Button(
                        onClick = onRequestPermissions,
                        colors = ButtonDefaults.buttonColors(containerColor = TruthAccent),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text("Grant Permissions", color = TruthDarkBg, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Header and Refresh Button
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "📡 Live Cellular Radio",
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = if (observation != null) {
                        "Last sampled: " + SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(Date(observation!!.timestampMs))
                    } else "No observation collected yet",
                    fontSize = 12.sp,
                    color = TruthMuted
                )
            }

            Button(
                onClick = { refreshRadio() },
                enabled = !isRefreshing && hasPermissions,
                colors = ButtonDefaults.buttonColors(containerColor = TruthCardBg),
                shape = RoundedCornerShape(6.dp)
            ) {
                if (isRefreshing) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), color = TruthAccent, strokeWidth = 2.dp)
                } else {
                    Text("Refresh", color = TruthAccent, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Main Serving Cell Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Operator & Tech Badge
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = observation?.operatorName ?: "Cellular Carrier",
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "PLMN: " + (observation?.operatorMccMnc ?: "N/A"),
                            fontSize = 12.sp,
                            color = TruthMuted
                        )
                    }

                    Box(
                        modifier = Modifier
                            .background(TruthAccent.copy(alpha = 0.2f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = observation?.networkType ?: "UNKNOWN",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = TruthAccent
                        )
                    }
                }

                HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)

                // Signal Level Bars
                SignalLevelIndicator(level = observation?.signalLevel ?: 0)

                HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)

                // Key Radio Metrics
                RadioMetricBar(
                    label = "LTE RSRP (Signal Power)",
                    value = observation?.rsrpDbm,
                    unit = "dBm",
                    quality = evaluateRsrpQuality(observation?.rsrpDbm)
                )

                RadioMetricBar(
                    label = "LTE RSRQ (Signal Quality)",
                    value = observation?.rsrqDb,
                    unit = "dB",
                    quality = evaluateRsrqQuality(observation?.rsrqDb)
                )

                // RSSNR / SINR (Explicitly showing when Nullable/Sentinel)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("LTE RSSNR (SINR proxy)", fontSize = 13.sp, color = TruthMuted)
                        if (observation?.rssnrDb == null) {
                            Text(
                                "Modem does not expose RSSNR (Nullable)",
                                fontSize = 11.sp,
                                color = TruthMuted
                            )
                        }
                    }
                    Text(
                        text = observation?.rssnrDb?.let { "${it / 10.0} dB" } ?: "N/A",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (observation?.rssnrDb != null) Color.White else TruthMuted
                    )
                }

                HorizontalDivider(color = Color.DarkGray, thickness = 0.5.dp)

                // Freshness & Serving Status
                MetricItemRow("Serving Cell Registered", if (observation?.isRegistered == true) "YES (Primary)" else "NO")
                MetricItemRow(
                    "CellInfo Freshness",
                    when (observation?.cellAgeStatus) {
                        "FRESH" -> "Fresh (${observation?.cellAgeMs}ms)"
                        "CACHED" -> "Cached (${(observation?.cellAgeMs ?: 0) / 1000}s ago)"
                        "CLOCK_SKEW" -> "Live (Vendor RIL clock skew)"
                        else -> "Live capture"
                    }
                )
                MetricItemRow(
                    "Location Status",
                    if (locationAccuracy != null) "GPS ±${locationAccuracy!!.toInt()}m" else "Pending lock"
                )
                MetricItemRow("H3 Res 9 Cell", observation?.h3IndexRes9 ?: "891f1d4847fffff")
            }
        }

        // Cell Identity & Technical Details (For session diagnostics)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "⚙️ Serving Cell Diagnostic Metadata",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                Text(
                    text = "Stored locally for cell correlation. Never uploaded to public backend.",
                    fontSize = 11.sp,
                    color = TruthMuted
                )

                MetricItemRow("Physical Cell ID (PCI)", observation?.pci?.toString() ?: "N/A")
                MetricItemRow("Tracking Area Code (TAC)", observation?.tac?.toString() ?: "N/A")
                MetricItemRow("Cell Identity (CI)", observation?.cellId?.toString() ?: "N/A")
                MetricItemRow("EARFCN / Frequency", observation?.earfcn?.toString() ?: "N/A")
                MetricItemRow("Channel Bandwidth", observation?.bandwidth?.let { "${it / 1000} MHz" } ?: "N/A")
                MetricItemRow("Channel Quality (CQI)", observation?.cqi?.toString() ?: "N/A")
                MetricItemRow("Timing Advance", observation?.timingAdvance?.toString() ?: "N/A")
            }
        }

        // Neighboring Cells Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg),
            shape = RoundedCornerShape(8.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📡 Neighboring Cells",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = "${observation?.neighborCellCount ?: 0} detected",
                        fontSize = 12.sp,
                        color = TruthAccent
                    )
                }

                if (observation?.neighborCells.isNullOrEmpty()) {
                    Text(
                        text = "No neighbor cells reported by modem.",
                        fontSize = 12.sp,
                        color = TruthMuted
                    )
                } else {
                    observation!!.neighborCells.forEachIndexed { idx, neighbor ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "#${idx + 1} ${neighbor.networkType} (PCI: ${neighbor.pci ?: "N/A"})",
                                fontSize = 12.sp,
                                color = Color.White
                            )
                            Text(
                                text = "RSRP: ${neighbor.rsrpDbm?.let { "$it dBm" } ?: "N/A"}",
                                fontSize = 12.sp,
                                fontFamily = FontFamily.Monospace,
                                color = TruthAccent
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SignalLevelIndicator(level: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text("Signal Level", fontSize = 13.sp, color = TruthMuted)
            Text(
                text = when (level) {
                    4 -> "Great (4 / 4)"
                    3 -> "Good (3 / 4)"
                    2 -> "Moderate (2 / 4)"
                    1 -> "Poor (1 / 4)"
                    else -> "No Signal (0 / 4)"
                },
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.Bottom) {
            for (bar in 1..4) {
                val height = (bar * 6 + 6).dp
                val active = bar <= level
                val barColor = when {
                    !active -> Color.DarkGray
                    level >= 3 -> TruthGreen
                    level == 2 -> TruthYellow
                    else -> TruthRed
                }
                Box(
                    modifier = Modifier
                        .width(8.dp)
                        .height(height)
                        .background(barColor, RoundedCornerShape(2.dp))
                )
            }
        }
    }
}

@Composable
fun RadioMetricBar(
    label: String,
    value: Int?,
    unit: String,
    quality: Pair<String, Color>
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column {
            Text(label, fontSize = 13.sp, color = TruthMuted)
            Text(quality.first, fontSize = 11.sp, color = quality.second, fontWeight = FontWeight.SemiBold)
        }
        Text(
            text = value?.let { "$it $unit" } ?: "N/A",
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold,
            color = if (value != null) Color.White else TruthMuted
        )
    }
}

@Composable
fun MetricItemRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 12.sp, color = TruthMuted)
        Text(text = value, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}

fun evaluateRsrpQuality(rsrp: Int?): Pair<String, Color> {
    if (rsrp == null) return Pair("Unavailable", TruthMuted)
    return when {
        rsrp >= -80 -> Pair("Excellent (>= -80 dBm)", TruthGreen)
        rsrp >= -95 -> Pair("Good (-80 to -95 dBm)", TruthGreen)
        rsrp >= -105 -> Pair("Fair (-95 to -105 dBm)", TruthYellow)
        rsrp >= -115 -> Pair("Poor (-105 to -115 dBm)", TruthOrange)
        else -> Pair("Very Poor (< -115 dBm)", TruthRed)
    }
}

fun evaluateRsrqQuality(rsrq: Int?): Pair<String, Color> {
    if (rsrq == null) return Pair("Unavailable", TruthMuted)
    return when {
        rsrq >= -10 -> Pair("Good (>= -10 dB)", TruthGreen)
        rsrq >= -15 -> Pair("Fair (-10 to -15 dB)", TruthYellow)
        else -> Pair("Poor (< -15 dB)", TruthRed)
    }
}
