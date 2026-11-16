package com.truthlayer.app.storage

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import com.truthlayer.app.storage.dao.ConnectivityProbeDao
import com.truthlayer.app.storage.dao.RadioMeasurementDao
import com.truthlayer.app.storage.dao.SurveySessionDao
import com.truthlayer.app.storage.entity.ConnectivityProbeEntity
import com.truthlayer.app.storage.entity.RadioMeasurementEntity
import com.truthlayer.app.storage.entity.SurveySessionEntity

@Database(
    entities = [
        SurveySessionEntity::class,
        RadioMeasurementEntity::class,
        ConnectivityProbeEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class TruthLayerDatabase : RoomDatabase() {
    abstract fun surveySessionDao(): SurveySessionDao
    abstract fun radioMeasurementDao(): RadioMeasurementDao
    abstract fun connectivityProbeDao(): ConnectivityProbeDao

    companion object {
        @Volatile
        private var INSTANCE: TruthLayerDatabase? = null

        fun getInstance(context: Context): TruthLayerDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    TruthLayerDatabase::class.java,
                    "truthlayer.db"
                ).fallbackToDestructiveMigration().build()
                INSTANCE = instance
                instance
            }
        }
    }
}
