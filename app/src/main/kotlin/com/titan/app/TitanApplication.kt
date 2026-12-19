package com.titan.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.titan.core.data.notification.NotificationChannels
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/** The app's `Application`: it holds the Hilt graph and configures WorkManager. */
@HiltAndroidApp
class TitanApplication :
    Application(),
    Configuration.Provider {

    @Inject
    lateinit var notificationChannels: NotificationChannels

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        notificationChannels.register()
    }
}
