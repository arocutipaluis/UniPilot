package com.unipilot.app

import android.app.Application
import com.unipilot.app.service.NotificationChannels

class UniPilotApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationChannels.ensureChannels(this)
    }
}
