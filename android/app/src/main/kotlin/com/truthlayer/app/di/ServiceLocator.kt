package com.truthlayer.app.di

import android.content.Context
import com.truthlayer.app.connectivity.ConnectivityProbeEngine
import com.truthlayer.app.location.LocationProviderClient
import com.truthlayer.app.radio.RadioMeasurementEngine
import com.truthlayer.app.repository.MeasurementRepository
import com.truthlayer.app.storage.TruthLayerDatabase
import com.truthlayer.app.survey.SurveyManager
import com.truthlayer.app.sync.UploadSyncManager
import java.util.UUID

object ServiceLocator {

    private var database: TruthLayerDatabase? = null
    var measurementRepository: MeasurementRepository? = null
        private set
    var radioEngine: RadioMeasurementEngine? = null
        private set
    var probeEngine: ConnectivityProbeEngine? = null
        private set
    var locationClient: LocationProviderClient? = null
        private set
    var syncManager: UploadSyncManager? = null
        private set
    var surveyManager: SurveyManager? = null
        private set

    // Pseudonymous installation identifier (persists per install, no PII)
    var contributorId: String = UUID.randomUUID().toString()
        private set

    fun initialize(context: Context) {
        val db = TruthLayerDatabase.getInstance(context)
        database = db

        val repo = MeasurementRepository(db)
        measurementRepository = repo

        val sync = UploadSyncManager(repo, contributorId)
        syncManager = sync

        surveyManager = SurveyManager(repo)

        radioEngine = RadioMeasurementEngine(context)
        probeEngine = ConnectivityProbeEngine(context)
        locationClient = LocationProviderClient(context)
    }
}
