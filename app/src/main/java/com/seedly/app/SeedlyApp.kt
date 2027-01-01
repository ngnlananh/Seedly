package com.seedly.app

import android.app.Application
import com.seedly.app.data.repository.SyncCoordinator
import com.seedly.app.reminder.ReminderNotificationManager
import com.seedly.app.widget.WidgetSync
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Inject

@HiltAndroidApp
class SeedlyApp : Application() {
    @Inject
    lateinit var syncCoordinator: SyncCoordinator

    @Inject
    lateinit var notificationManager: ReminderNotificationManager

    @Inject lateinit var widgetSync: WidgetSync

    override fun onCreate() {
        super.onCreate()
        notificationManager.ensureChannels()
        syncCoordinator.start()
        widgetSync.start(CoroutineScope(SupervisorJob() + Dispatchers.Default))
    }
}
