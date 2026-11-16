package com.truthlayer.app.storage.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "radio_measurement",
    foreignKeys = [
        ForeignKey(
            entity = SurveySessionEntity::class,
            parentColumns = ["sessionId"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index("sessionId"),
        Index("timestampMs"),
        Index("h3IndexRes9")
    ]
)
data class RadioMeasurementEntity(
    @PrimaryKey
    val measurementId: String,
    val sessionId: String,
    val timestampMs: Long,
    val networkType: String,
    val operatorName: String? = null,
    val operatorMccMnc: String? = null,
    val rsrpDbm: Int? = null,
    val rsrqDb: Int? = null,
    val rssnrDb: Int? = null,
    val ssRsrpDbm: Int? = null,
    val ssRsrqDb: Int? = null,
    val ssSinrDb: Int? = null,
    val cellId: Long? = null,
    val tac: Int? = null,
    val h3IndexRes9: String,
    val locationAccuracyM: Float? = null,
    val isRegistered: Boolean = true,
    val isUploaded: Int = 0 // 0 = pending, 1 = uploaded
)
