package com.truthlayer.app.storage.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.truthlayer.app.storage.entity.UploadQueueEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UploadQueueDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: UploadQueueEntity)

    @Update
    suspend fun updateItem(item: UploadQueueEntity)

    @Query("SELECT * FROM upload_queue WHERE status = 'PENDING' ORDER BY createdAtMs ASC LIMIT :limit")
    suspend fun getPendingItems(limit: Int = 50): List<UploadQueueEntity>

    @Query("SELECT * FROM upload_queue ORDER BY createdAtMs DESC")
    fun getAllItems(): Flow<List<UploadQueueEntity>>

    @Query("UPDATE upload_queue SET status = :status, attemptCount = attemptCount + 1, lastAttemptMs = :attemptMs, errorMessage = :error WHERE queueId = :queueId")
    suspend fun updateStatus(queueId: String, status: String, attemptMs: Long = System.currentTimeMillis(), error: String? = null)

    @Query("UPDATE upload_queue SET status = 'UPLOADED', lastAttemptMs = :attemptMs, errorMessage = null WHERE queueId = :queueId")
    suspend fun markUploaded(queueId: String, attemptMs: Long = System.currentTimeMillis())

    @Query("SELECT COUNT(*) FROM upload_queue WHERE status = :status")
    suspend fun getCountByStatus(status: String): Int

    @Query("SELECT COUNT(*) FROM upload_queue WHERE status = :status")
    fun observeCountByStatus(status: String): Flow<Int>

    @Query("DELETE FROM upload_queue WHERE status = 'UPLOADED' AND createdAtMs < :beforeMs")
    suspend fun purgeUploadedBefore(beforeMs: Long)

    @Query("SELECT * FROM upload_queue WHERE queueId = :queueId")
    suspend fun getItemById(queueId: String): UploadQueueEntity?
}
