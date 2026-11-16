package com.truthlayer.m0

import android.app.Application
import android.os.Build
import android.telephony.TelephonyManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.truthlayer.m0.checks.*
import com.truthlayer.m0.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

sealed class SpikeState {
    object Idle : SpikeState()
    object Running : SpikeState()
    data class Complete(val report: FeasibilityReport) : SpikeState()
    data class Error(val message: String) : SpikeState()
}

class SpikeViewModel(application: Application) : AndroidViewModel(application) {

    private val _state = MutableStateFlow<SpikeState>(SpikeState.Idle)
    val state: StateFlow<SpikeState> = _state

    private val ctx get() = getApplication<Application>().applicationContext

    fun runFeasibilityCheck() {
        if (_state.value is SpikeState.Running) return
        _state.value = SpikeState.Running

        viewModelScope.launch(Dispatchers.IO) {
            try {
                val tm = ctx.getSystemService(android.content.Context.TELEPHONY_SERVICE) as TelephonyManager

                // Battery baseline
                val battery = BatteryChecker(ctx).check()

                // Radio
                val radio = RadioChecker(ctx).check()

                // Connectivity probe (runs on IO dispatcher — network call)
                val probe = ConnectivityProber().probe()

                // Location (FusedLocation + Platform fallback)
                val location = LocationChecker(ctx).check()

                // Storage
                val storage = StorageChecker(ctx).check()

                val report = FeasibilityReport(
                    deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}",
                    androidVersion = Build.VERSION.SDK_INT,
                    androidRelease = Build.VERSION.RELEASE,
                    carrier = tm.networkOperatorName.takeIf { it.isNotEmpty() },
                    testTimestampMs = System.currentTimeMillis(),
                    radioCheck = radio,
                    connectivityProbe = probe,
                    locationResult = location,
                    storageResult = storage,
                    batteryResult = battery,
                    overallNotes = buildNotes(radio, probe, location, storage)
                )

                _state.value = SpikeState.Complete(report)
            } catch (e: Exception) {
                _state.value = SpikeState.Error(e.message ?: "Unknown error")
            }
        }
    }

    private fun buildNotes(
        radio: RadioCheckResult?,
        probe: ConnectivityProbeResult?,
        location: LocationResult?,
        storage: StorageResult?
    ): String {
        val notes = mutableListOf<String>()
        if (radio?.error != null) notes.add("Radio issue: ${radio.error}")
        if (probe?.overallSuccess == false) notes.add("Probe failed at stage: ${probe.failureStage}")
        if (location?.error != null) notes.add("Location issue: ${location.error}")
        if (storage?.writeSucceeded == false) notes.add("Storage write failed: ${storage.error}")
        return notes.joinToString("; ").ifEmpty { "All checks completed" }
    }
}
