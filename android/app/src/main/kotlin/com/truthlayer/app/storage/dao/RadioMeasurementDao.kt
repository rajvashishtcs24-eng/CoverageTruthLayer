package com.truthlayer.app.storage.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface RadioMeasurementDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMeasurement(measurement: RadioMeasurementEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(measurements: List<RadioMeasurementEntity>)

    @Query("SELECT * FROM radio_measurement WHERE sessionId = :sessionId ORDER BY timestampMs DESC")
    fun getMeasurementsForSession(sessionId: String): Flow<List<RadioMeasurementEntity>>

    @Query("SELECT * FROM radio_measurement WHERE sessionId = :sessionId AND timestampMs >= :sinceMs ORDER BY timestampMs DESC")
    suspend fun getRecentMeasurements(sessionId: String, sinceMs: Long): List<RadioMeasurementEntity>

    @Query("SELECT * FROM radio_measurement WHERE isUploaded = 0 ORDER BY timestampMs ASC LIMIT :limit")
    suspend fun getPendingUploads(limit: Int = 100): List<RadioMeasurementEntity>

    @Query("UPDATE radio_measurement SET isUploaded = 1 WHERE measurementId IN (:ids)")
    suspend fun markUploaded(ids: List<String>)

    @Query("SELECT COUNT(*) FROM radio_measurement")
    suspend fun getTotalCount(): Int

    @Query("SELECT COUNT(*) FROM radio_measurement WHERE sessionId = :sessionId")
    suspend fun getCountForSession(sessionId: String): Int
}
