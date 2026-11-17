package com.truthlayer.app.domain.model

data class NeighborCellSummary(
    val networkType: String,
    val pci: Int? = null,
    val rsrpDbm: Int? = null,
    val rsrqDb: Int? = null,
    val signalLevel: Int = 0
)

data class RadioObservation(
    val networkType: String,
    val operatorName: String? = null,
    val operatorMccMnc: String? = null,
    val rsrpDbm: Int? = null,
    val rsrqDb: Int? = null,
    val rssnrDb: Int? = null,
    val ssRsrpDbm: Int? = null,
    val ssRsrqDb: Int? = null,
    val ssSinrDb: Int? = null,
    val signalLevel: Int = 0,
    val isRegistered: Boolean = true,
    val cellAgeMs: Long? = null,
    val cellAgeStatus: String = "FRESH", // FRESH, CACHED, CLOCK_SKEW, UNKNOWN
    val cellId: Long? = null,
    val pci: Int? = null,
    val tac: Int? = null,
    val earfcn: Int? = null,
    val bandwidth: Int? = null,
    val cqi: Int? = null,
    val timingAdvance: Int? = null,
    val neighborCellCount: Int = 0,
    val neighborCells: List<NeighborCellSummary> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis(),
    val h3IndexRes9: String = "891f1d4847fffff",
    val locationAccuracyM: Float? = null
)
