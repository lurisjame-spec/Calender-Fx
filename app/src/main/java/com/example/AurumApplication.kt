package com.example

import android.app.Application
import android.util.Log
import androidx.work.Configuration
import com.example.app.AppContainer
import com.example.data.sync.AlertScheduler
import com.example.notifications.NotificationHelper

class AurumApplication : Application(), Configuration.Provider {
    lateinit var container: AppContainer
        private set

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setMinimumLoggingLevel(Log.INFO)
            .build()

    override fun onCreate() {
        super.onCreate()
        // NOTE: Firebase App Check is intentionally NOT initialized here.
        // It is initialized strictly in MainActivity.onCreate() with launch intent.
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        AlertScheduler.configurePeriodicSync(this, intervalHours = 6)
    }
}
