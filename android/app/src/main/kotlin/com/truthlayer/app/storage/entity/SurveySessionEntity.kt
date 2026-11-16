package com.truthlayer.app.storage.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "survey_session")
data class SurveySessionEntity(
    @PrimaryKey
    val sessionId: String,
    val startedAt: Long,
    val endedAt: Long? = null,
    val operatorName: String? = null,
    val deviceModel: String,
    val androidVersion: Int,
    val measurementCount: Int = 0,
    val uploadStatus: String = "PENDING",
    val notes: String? = null
)
