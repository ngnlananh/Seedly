package com.seedly.app.reminder

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.seedly.app.widget.WidgetSync
import dagger.hilt.android.EntryPointAccessors

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val targetType = inputData.getString(ReminderScheduler.EXTRA_TARGET_TYPE)
            ?.let { runCatching { ReminderTargetType.valueOf(it) }.getOrNull() }
            ?: return Result.failure()
        val targetId = inputData.getString(ReminderScheduler.EXTRA_TARGET_ID)
            ?: return Result.failure()
        val kind = inputData.getString(ReminderScheduler.EXTRA_KIND)
            ?.let { runCatching { ReminderKind.valueOf(it) }.getOrNull() }
            ?: return Result.failure()

        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ReminderEntryPoint::class.java
        )
        entryPoint.reminderExecutor().execute(targetType, targetId, kind)
        return Result.success()
    }
}

class RescheduleRemindersWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val entryPoint = EntryPointAccessors.fromApplication(
            applicationContext,
            ReminderEntryPoint::class.java
        )
        entryPoint.reminderExecutor().rescheduleAll()
        WidgetSync.refresh(applicationContext)
        return Result.success()
    }
}
