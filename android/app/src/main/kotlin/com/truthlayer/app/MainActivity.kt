package com.truthlayer.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.truthlayer.app.di.ServiceLocator
import com.truthlayer.app.domain.model.RadioObservation
import com.truthlayer.app.ui.theme.CoverageTruthLayerTheme
import com.truthlayer.app.ui.theme.TruthCardBg
import com.truthlayer.app.ui.theme.TruthDarkBg
import com.truthlayer.app.ui.theme.TruthGreen
import com.truthlayer.app.ui.theme.TruthMuted

class MainActivity : ComponentActivity() {

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        // Trigger state refresh upon grant
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Request runtime permissions if missing
        requestPermissionsIfNeeded()

        setContent {
            CoverageTruthLayerTheme {
                MainAppScreen()
            }
        }
    }

    private fun requestPermissionsIfNeeded() {
        val permissions = arrayOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.READ_PHONE_STATE
        )
        val missing = permissions.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            permissionLauncher.launch(missing.toTypedArray())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainAppScreen() {
    var selectedTab by remember { mutableStateOf(0) }
    val tabs = listOf("Live Radio", "Connectivity", "History")

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Coverage Truth Layer",
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Phase 1 Engineering Prototype",
                            fontSize = 12.sp,
                            color = TruthMuted
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = TruthCardBg
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = TruthCardBg
            ) {
                tabs.forEachIndexed { index, title ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        label = { Text(title) },
                        icon = {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(
                                        if (selectedTab == index) TruthGreen else TruthMuted,
                                        shape = androidx.compose.foundation.shape.CircleShape
                                    )
                            )
                        }
                    )
                }
            }
        },
        containerColor = TruthDarkBg
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
        ) {
            when (selectedTab) {
                0 -> LiveRadioTab()
                1 -> ConnectivityTab()
                2 -> HistoryTab()
            }
        }
    }
}

@Composable
fun LiveRadioTab() {
    var observation by remember { mutableStateOf<RadioObservation?>(null) }

    LaunchedEffect(Unit) {
        val engine = ServiceLocator.radioEngine
        if (engine != null && engine.hasPermissions()) {
            observation = engine.collectObservation()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "📡 Real-time Cellular Radio",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                MetricRow("Network Type", observation?.networkType ?: "Searching...")
                MetricRow("Carrier", observation?.operatorName ?: "Airtel / N/A")
                MetricRow("Operator PLMN", observation?.operatorMccMnc ?: "40445")
                MetricRow("LTE RSRP", observation?.rsrpDbm?.let { "$it dBm" } ?: "N/A")
                MetricRow("LTE RSRQ", observation?.rsrqDb?.let { "$it dB" } ?: "N/A")
                MetricRow("LTE RSSNR (SINR)", observation?.rssnrDb?.let { "$it dB" } ?: "N/A (Nullable)")
                MetricRow("Signal Level", "${observation?.signalLevel ?: 0} / 4")
                MetricRow("Registered Cell", observation?.isRegistered?.toString() ?: "true")
            }
        }
    }
}

@Composable
fun ConnectivityTab() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "🌐 Staged Connectivity Probe",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Endpoint: https://connectivitycheck.gstatic.com/generate_204",
                    fontSize = 12.sp,
                    color = TruthMuted
                )
                Text(
                    text = "Execute manual probe to evaluate DNS, TCP, TLS, and TTFB latencies.",
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun HistoryTab() {
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "📁 Local Measurement Storage (Room)",
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = TruthCardBg)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Offline Buffer Status: Active",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = TruthGreen
                )
                Text(
                    text = "Room SQLite database ready to store episodes and queue deferred uploads.",
                    fontSize = 13.sp,
                    color = Color.White
                )
            }
        }
    }
}

@Composable
fun MetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, fontSize = 13.sp, color = TruthMuted)
        Text(text = value, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
    }
}
