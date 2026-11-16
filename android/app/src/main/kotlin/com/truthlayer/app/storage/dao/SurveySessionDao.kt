package com.truthlayer.app.storage.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.truthlayer.app.storage.entity.SurveySessionEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SurveySessionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: SurveySessionEntity)

    @Update
    suspend fun updateSession(session: SurveySessionEntity)

    @Query("SELECT * FROM survey_session ORDER BY startedAt DESC")
    fun getAllSessions(): Flow<List<SurveySessionEntity>>

    @Query("SELECT * FROM survey_session WHERE sessionId = :sessionId")
    suspend fun getSessionById(sessionId: String): SurveySessionEntity?

    @Query("UPDATE survey_session SET measurementCount = :count WHERE sessionId = :sessionId")
    suspend fun updateMeasurementCount(sessionId: String, count: Int)

    @Query("UPDATE survey_session SET uploadStatus = :status WHERE sessionId = :sessionId")
    suspend fun updateUploadStatus(sessionId: String, status: String)
}
