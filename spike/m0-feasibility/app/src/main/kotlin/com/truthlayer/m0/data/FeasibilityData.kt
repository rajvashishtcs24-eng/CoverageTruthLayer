package com.truthlayer.m0.data

/** Availability status for a metric or capability */
enum class MetricStatus {
    AVAILABLE,
    UNAVAILABLE,
    SENTINEL_VALUE,
    PERMISSION_DENIED,
    EXCEPTION
}

data class RadioMetricResult(
    val metricName: String,
    val status: MetricStatus,
    val value: String?,         // Human-readable value or null
    val rawValue: Int?,         // Raw integer from API
    val notes: String = ""
)

data class RadioCheckResult(
    val networkType: String,         // LTE, NR, WCDMA, UNKNOWN etc.
    val operatorName: String?,
    val mccMnc: String?,
    val metrics: List<RadioMetricResult>,
    val cellInfoTimestampMs: Long?,  // CellInfo.getTimestampNanos() / 1_000_000
    val cellInfoAgeMs: Long?,        // System.currentTimeMillis() - cellInfoTimestampMs
    val isRegistered: Boolean,
    val error: String? = null
)

data class ProbeStageResult(
    val stageName: String,
    val durationMs: Long?,
    val succeeded: Boolean,
    val error: String? = null
)

data class ConnectivityProbeResult(
    val targetUrl: String,
    val dnsDurationMs: Long?,
    val tcpDurationMs: Long?,
    val tlsDurationMs: Long?,
    val httpResponseMs: Long?,
    val transferSizeBytes: Long?,
    val httpStatusCode: Int?,
    val overallSuccess: Boolean,
    val failureStage: String?,   // DNS / TCP / TLS / HTTP / TRANSFER / null
    val error: String? = null
)

data class LocationResult(
    val provider: String?,
    val latitudeApprox: Double?,   // Rounded to 3 decimal places for spike logging
    val longitudeApprox: Double?,  // Rounded to 3 decimal places for spike logging
    val accuracyM: Float?,
    val altitudeM: Double?,
    val fixTimeMs: Long?,          // Time from request to fix
    val error: String? = null
)

data class StorageResult(
    val writeSucceeded: Boolean,
    val readSucceeded: Boolean,
    val writeTimeMs: Long?,
    val readTimeMs: Long?,
    val error: String? = null
)

data class BatteryResult(
    val levelPercent: Int?,
    val isCharging: Boolean?,
    val isPowerSaveMode: Boolean?,
    val temperature: Float?         // Celsius
)

data class FeasibilityReport(
    val deviceModel: String,
    val androidVersion: Int,
    val androidRelease: String,
    val carrier: String?,
    val testTimestampMs: Long,
    val radioCheck: RadioCheckResult?,
    val connectivityProbe: ConnectivityProbeResult?,
    val locationResult: LocationResult?,
    val storageResult: StorageResult?,
    val batteryResult: BatteryResult?,
    val overallNotes: String = ""
)
