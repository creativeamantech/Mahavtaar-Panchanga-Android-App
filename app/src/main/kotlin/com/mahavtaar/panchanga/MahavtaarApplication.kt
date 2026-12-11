package com.mahavtaar.panchanga

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.mahavtaar.panchanga.notifications.LiveRunningNotificationManager
import com.mahavtaar.panchanga.notifications.PanchangaNotificationScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class MahavtaarApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var notificationScheduler: PanchangaNotificationScheduler

    @Inject
    lateinit var liveRunningNotificationManager: LiveRunningNotificationManager

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder().apply {
            if (::workerFactory.isInitialized) {
                setWorkerFactory(workerFactory)
            }
        }.build()

    override fun onCreate() {
        runCatching {
            if (com.google.firebase.FirebaseApp.getApps(this).isEmpty()) {
                com.google.firebase.FirebaseApp.initializeApp(this)
            }
        }
        super.onCreate()
        runCatching { notificationScheduler.ensureChannelExists() }
        runCatching { liveRunningNotificationManager.ensureChannelExists() }
        runCatching { notificationScheduler.ensureDailySchedule() }
        runCatching { liveRunningNotificationManager.syncAsync(allowChimeOnTattvaChange = false) }
    }
}
