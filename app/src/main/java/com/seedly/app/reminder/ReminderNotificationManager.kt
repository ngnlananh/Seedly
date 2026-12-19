package com.seedly.app.reminder

import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.seedly.app.MainActivity
import com.seedly.app.R
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ReminderNotificationManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    fun ensureChannels() {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val reminderChannel = NotificationChannel(
            CHANNEL_REMINDERS,
            context.getString(R.string.notification_channel_reminders_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_reminders_desc)
        }
        val alertChannel = NotificationChannel(
            CHANNEL_ALERTS,
            context.getString(R.string.notification_channel_alerts_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.notification_channel_alerts_desc)
        }
        manager.createNotificationChannel(reminderChannel)
        manager.createNotificationChannel(alertChannel)
    }

    @SuppressLint("MissingPermission")
    fun showReminderNotification(
        notificationKey: String,
        kind: ReminderKind,
        title: String,
        withSound: Boolean
    ) {
        if (!NotificationPermissionHelper.hasNotificationPermission(context)) return
        ensureChannels()

        val channelId = when (kind) {
            ReminderKind.UPCOMING, ReminderKind.OVERDUE -> CHANNEL_ALERTS
            ReminderKind.ON_TIME, ReminderKind.HABIT, ReminderKind.DAILY, ReminderKind.STREAK_ALERT -> CHANNEL_REMINDERS
        }

        val (notifTitle, notifBody) = when (kind) {
            ReminderKind.ON_TIME -> context.getString(R.string.notif_task_on_time_title) to title
            ReminderKind.UPCOMING -> context.getString(R.string.notif_task_upcoming_title) to
                context.getString(R.string.notif_task_upcoming_body, title)
            ReminderKind.OVERDUE -> context.getString(R.string.notif_task_overdue_title) to
                context.getString(R.string.notif_task_overdue_body, title)
            ReminderKind.HABIT -> context.getString(R.string.notif_habit_on_time_title) to title
            ReminderKind.DAILY -> context.getString(R.string.notif_daily_title) to
                context.getString(R.string.notif_daily_body)
            ReminderKind.STREAK_ALERT -> context.getString(R.string.notif_streak_title) to
                context.getString(R.string.notif_streak_body, title)
        }

        val openHomeIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_HOME, true)
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            ReminderTimeCalculator.stableId("open_home:$notificationKey"),
            openHomeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(notifTitle)
            .setContentText(notifBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(notifBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setSilent(!withSound)
            .setContentIntent(contentPendingIntent)
            .build()

        NotificationManagerCompat.from(context).notify(
            ReminderTimeCalculator.stableId(notificationKey),
            notification
        )
    }

    companion object {
        const val CHANNEL_REMINDERS = "seedly_reminders"
        const val CHANNEL_ALERTS = "seedly_alerts"
        const val EXTRA_OPEN_HOME = "extra_open_home"
    }
}
