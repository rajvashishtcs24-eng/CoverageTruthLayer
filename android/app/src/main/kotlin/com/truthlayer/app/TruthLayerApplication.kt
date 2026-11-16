package com.truthlayer.app

import android.app.Application
import com.truthlayer.app.di.ServiceLocator

class TruthLayerApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.initialize(this)
    }
}
