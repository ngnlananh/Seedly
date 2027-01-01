package com.seedly.app.reminder

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.EntryPointAccessors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ReminderScheduler.ACTION_TRIGGER_REMINDER) return

        val targetType = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_TYPE)
            ?.let { runCatching { ReminderTargetType.valueOf(it) }.getOrNull() }
            ?: return
        val targetId = intent.getStringExtra(ReminderScheduler.EXTRA_TARGET_ID) ?: return
        val kind = intent.getStringExtra(ReminderScheduler.EXTRA_KIND)
            ?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
            ?: return

        val pendingResult = goAsync()
        val appContext = context.applicationContext
        val entryPoint = EntryPointAccessors.fromApplication(appContext, ReminderEntryPoint::class.java)

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                entryPoint.reminderExecutor().execute(targetType, targetId, kind)
            } finally {
                pendingResult.finish()
            }
        }
    }
}
