package com.seedly.app.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.seedly.app.reminder.ReminderScheduler
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val repository: SettingsRepository,
    private val reminderScheduler: ReminderScheduler
) : ViewModel() {

    // null = chưa đọc xong
    val settings = repository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    fun update(transform: (AppSettings) -> AppSettings) {
        val previous = settings.value
        viewModelScope.launch {
            repository.update(transform)
            val updated = settings.value
            when {
                previous == null || updated == null -> reminderScheduler.rescheduleAll()
                previous.timeZone != updated.timeZone -> reminderScheduler.rescheduleAll()
                else -> {
                    if (previous.dailyReminder != updated.dailyReminder ||
                        previous.reminderMinutes != updated.reminderMinutes
                    ) {
                        reminderScheduler.scheduleDailyReminder()
                    }
                    if (previous.streakAlert != updated.streakAlert) {
                        reminderScheduler.scheduleStreakAlert()
                    }
                }
            }
        }
    }
}
