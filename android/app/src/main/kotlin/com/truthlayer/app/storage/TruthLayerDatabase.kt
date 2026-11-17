package com.truthlayer.app.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.truthlayer.app.storage.dao.ConnectivityProbeDao
import com.truthlayer.app.storage.dao.RadioMeasurementDao
import com.truthlayer.app.storage.dao.SurveySessionDao
import com.truthlayer.app.storage.dao.UploadQueueDao
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import com.truthlayer.app.storage.entity.SurveySessionEntity
import com.truthlayer.app.storage.entity.UploadQueueEntity

@Database(
    entities = [
        SurveySessionEntity::class,
        RadioMeasurementEntity::class,
        ConnectivityProbeEntity::class,
        UploadQueueEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class TruthLayerDatabase : RoomDatabase() {
    abstract fun surveySessionDao(): SurveySessionDao
    abstract fun radioMeasurementDao(): RadioMeasurementDao
    abstract fun connectivityProbeDao(): ConnectivityProbeDao
    abstract fun uploadQueueDao(): UploadQueueDao

    companion object {
        @Volatile
        private var INSTANCE: TruthLayerDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // Add new columns to connectivity_probe
                db.execSQL("ALTER TABLE connectivity_probe ADD COLUMN serverHealthAtProbe TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE connectivity_probe ADD COLUMN isPaired INTEGER NOT NULL DEFAULT 0")

                // Create upload_queue table
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS upload_queue (
                        queueId TEXT NOT NULL PRIMARY KEY,
                        sessionId TEXT NOT NULL,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        recordCount INTEGER NOT NULL,
                        payloadJson TEXT NOT NULL,
                        attemptCount INTEGER NOT NULL DEFAULT 0,
                        createdAtMs INTEGER NOT NULL,
                        lastAttemptMs INTEGER DEFAULT NULL,
                        errorMessage TEXT DEFAULT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_upload_queue_sessionId ON upload_queue (sessionId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_upload_queue_status ON upload_queue (status)")
            }
        }

        fun getInstance(context: Context): TruthLayerDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TruthLayerDatabase::class.java,
                    "truthlayer.db"
                )
                    .addMigrations(MIGRATION_1_2)
                    .fallbackToDestructiveMigration()
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }
}
