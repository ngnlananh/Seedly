package com.seedly.app

import android.app.Application
import com.seedly.app.reminder.ReminderNotificationManager
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SeedlyApp : Application() {
    @Inject
    lateinit var notificationManager: ReminderNotificationManager

    override fun onCreate() {
        super.onCreate()
        notificationManager.ensureChannels()
    }
}
