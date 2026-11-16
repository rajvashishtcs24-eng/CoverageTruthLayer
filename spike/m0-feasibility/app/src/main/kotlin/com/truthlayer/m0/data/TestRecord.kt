package com.truthlayer.m0.data

import android.content.Context
import androidx.room.*

@Entity(tableName = "test_records")
data class TestRecord(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val payload: String    // JSON string for spike simplicity
)

@Dao
interface TestRecordDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(record: TestRecord)
    
    @Query("SELECT * FROM test_records WHERE id = :id")
    suspend fun getById(id: String): TestRecord?
    
    @Query("DELETE FROM test_records")
    suspend fun deleteAll()
}

@Database(entities = [TestRecord::class], version = 1, exportSchema = false)
abstract class FeasibilityDatabase : RoomDatabase() {
    abstract fun testRecordDao(): TestRecordDao
    
    companion object {
        @Volatile private var INSTANCE: FeasibilityDatabase? = null
        
        fun getInstance(context: Context): FeasibilityDatabase {
            return INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    FeasibilityDatabase::class.java,
                    "feasibility_spike.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
