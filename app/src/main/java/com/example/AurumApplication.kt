package com.example

import android.app.Application
import com.example.app.AppContainer
import com.example.data.sync.AlertScheduler
import com.example.notifications.NotificationHelper

class AurumApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        // NOTE: Firebase App Check is intentionally NOT initialized here.
        // It is initialized strictly in MainActivity.onCreate() with launch intent.
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        AlertScheduler.configurePeriodicSync(this, intervalHours = 6)
    }
}
