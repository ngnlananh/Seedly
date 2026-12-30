package com.seedly.app.settings

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import com.seedly.app.data.local.entity.SyncEntityType
import com.seedly.app.data.repository.NoOpSyncQueueRecorder
import com.seedly.app.data.repository.SyncQueueRecorder
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.DayOfWeek
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

enum class ThemeMode { SYSTEM, LIGHT, DARK }
enum class Accent { GREEN, BLUE, ORANGE, PURPLE }
enum class Language(val tag: String, val label: String) { VI("vi", "Tiếng Việt"), EN("en", "English") }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accent: Accent = Accent.GREEN,
    val language: Language = Language.VI,
    val timeZone: String = "", // rỗng = theo máy
    val firstDay: DayOfWeek = DayOfWeek.MONDAY,
    val dailyReminder: Boolean = false,
    val reminderMinutes: Int = 8 * 60,
    val streakAlert: Boolean = false,
    val sound: Boolean = false
) {
    /** Múi giờ để truyền vào DateTimeUtils. */
    val zone: ZoneId get() = if (timeZone.isEmpty()) ZoneId.systemDefault() else ZoneId.of(timeZone)
}

private val Context.themeDataStore by preferencesDataStore(name = "theme_settings")

private val THEME = stringPreferencesKey("theme_mode")
private val ACCENT = stringPreferencesKey("accent")
private val LANGUAGE = stringPreferencesKey("language")
private val ZONE = stringPreferencesKey("time_zone")
private val FIRST_DAY = stringPreferencesKey("first_day")
private val REMINDER = booleanPreferencesKey("daily_reminder")
private val REMINDER_AT = intPreferencesKey("reminder_minutes")
private val STREAK = booleanPreferencesKey("streak_alert")
private val SOUND = booleanPreferencesKey("sound")
private val UPDATED_AT = longPreferencesKey("updated_at")

inline fun <reified T : Enum<T>> String?.toSettingEnum(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default

private fun Preferences.toSettings() = AppSettings(
    themeMode = this[THEME].toSettingEnum(ThemeMode.SYSTEM),
    accent = this[ACCENT].toSettingEnum(Accent.GREEN),
    language = this[LANGUAGE].toSettingEnum(Language.VI),
    timeZone = this[ZONE] ?: "",
    firstDay = this[FIRST_DAY].toSettingEnum(DayOfWeek.MONDAY),
    dailyReminder = this[REMINDER] ?: false,
    reminderMinutes = this[REMINDER_AT] ?: 8 * 60,
    streakAlert = this[STREAK] ?: false,
    sound = this[SOUND] ?: false
)

data class SyncedSettings(
    val settings: AppSettings,
    val updatedAt: Long
)

interface SettingsSyncStore {
    suspend fun getSettings(): SyncedSettings
    suspend fun applyRemoteSettings(synced: SyncedSettings)
    suspend fun resetToDefaults()
}

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val syncQueueRecorder: SyncQueueRecorder
) : SettingsSyncStore {

    val settings = context.themeDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        val now = System.currentTimeMillis()
        context.themeDataStore.edit { p ->
            val s = transform(p.toSettings())
            writeSettings(p, s, now)
        }
        syncQueueRecorder.recordUpsert(SyncEntityType.SETTINGS, SyncEntityType.SETTINGS_ID, now)
    }

    override suspend fun getSettings(): SyncedSettings {
        val prefs = context.themeDataStore.data
            .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
            .first()
        return SyncedSettings(
            settings = prefs.toSettings(),
            updatedAt = prefs[UPDATED_AT] ?: 0L
        )
    }

    override suspend fun applyRemoteSettings(synced: SyncedSettings) {
        context.themeDataStore.edit { p ->
            writeSettings(p, synced.settings, synced.updatedAt)
        }
    }

    override suspend fun resetToDefaults() {
        context.themeDataStore.edit { p ->
            p.clear()
        }
    }

    private fun writeSettings(p: MutablePreferences, s: AppSettings, updatedAt: Long) {
        p[THEME] = s.themeMode.name
        p[ACCENT] = s.accent.name
        p[LANGUAGE] = s.language.name
        p[ZONE] = s.timeZone
        p[FIRST_DAY] = s.firstDay.name
        p[REMINDER] = s.dailyReminder
        p[REMINDER_AT] = s.reminderMinutes
        p[STREAK] = s.streakAlert
        p[SOUND] = s.sound
        p[UPDATED_AT] = updatedAt
    }
}
