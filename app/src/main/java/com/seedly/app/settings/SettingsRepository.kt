package com.seedly.app.settings

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import java.time.DayOfWeek
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.catch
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

private inline fun <reified T : Enum<T>> String?.toEnum(default: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: default

private fun Preferences.toSettings() = AppSettings(
    themeMode = this[THEME].toEnum(ThemeMode.SYSTEM),
    accent = this[ACCENT].toEnum(Accent.GREEN),
    language = this[LANGUAGE].toEnum(Language.VI),
    timeZone = this[ZONE] ?: "",
    firstDay = this[FIRST_DAY].toEnum(DayOfWeek.MONDAY),
    dailyReminder = this[REMINDER] ?: false,
    reminderMinutes = this[REMINDER_AT] ?: 8 * 60,
    streakAlert = this[STREAK] ?: false,
    sound = this[SOUND] ?: false
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    val settings = context.themeDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { it.toSettings() }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.themeDataStore.edit { p ->
            val s = transform(p.toSettings())
            p[THEME] = s.themeMode.name
            p[ACCENT] = s.accent.name
            p[LANGUAGE] = s.language.name
            p[ZONE] = s.timeZone
            p[FIRST_DAY] = s.firstDay.name
            p[REMINDER] = s.dailyReminder
            p[REMINDER_AT] = s.reminderMinutes
            p[STREAK] = s.streakAlert
            p[SOUND] = s.sound
        }
    }
}
