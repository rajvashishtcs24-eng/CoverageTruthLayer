package com.truthlayer.app.storage.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface ConnectivityProbeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProbe(probe: ConnectivityProbeEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(probes: List<ConnectivityProbeEntity>)

    @Query("SELECT * FROM connectivity_probe WHERE sessionId = :sessionId ORDER BY timestampMs DESC")
    fun getProbesForSession(sessionId: String): Flow<List<ConnectivityProbeEntity>>

    @Query("SELECT * FROM connectivity_probe WHERE isUploaded = 0 ORDER BY timestampMs ASC LIMIT :limit")
    suspend fun getPendingUploads(limit: Int = 100): List<ConnectivityProbeEntity>

    @Query("UPDATE connectivity_probe SET isUploaded = 1 WHERE probeId IN (:ids)")
    suspend fun markUploaded(ids: List<String>)

    @Query("SELECT COUNT(*) FROM connectivity_probe")
    suspend fun getTotalCount(): Int

    @Query("SELECT COUNT(*) FROM connectivity_probe WHERE sessionId = :sessionId")
    suspend fun getCountForSession(sessionId: String): Int

    @Query("SELECT COUNT(*) FROM connectivity_probe WHERE sessionId = :sessionId AND success = 1")
    suspend fun getSuccessCountForSession(sessionId: String): Int

    @Query("SELECT COUNT(*) FROM connectivity_probe WHERE sessionId = :sessionId AND isPaired = 1")
    suspend fun getPairedCountForSession(sessionId: String): Int
}
