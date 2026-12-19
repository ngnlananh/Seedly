package com.seedly.app.ui.list

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

private val Context.completionDataStore by preferencesDataStore(name = "completion_log")
private val ENTRIES = stringSetPreferencesKey("entries")
private const val KEEP_MILLIS = 3L * 24 * 60 * 60 * 1000 // danh sách chỉ cần việc của hôm nay

/**
 * Ghi lại lúc công việc được tick xong, để danh sách biết việc nào hoàn thành hôm nay
 * và việc nào xong trễ hạn. Bảng công việc chỉ lưu "đã xong hay chưa".
 * Mỗi mục có dạng "task:<id>|<mili giây>", mục cũ hơn 3 ngày tự xóa.
 */
@Singleton
class CompletionLog @Inject constructor(
    @ApplicationContext private val context: Context
) {
    /** Khóa hoạt động -> lúc tick xong (mili giây). */
    val completedAt: Flow<Map<String, Long>> = context.completionDataStore.data
        .catch { if (it is IOException) emit(emptyPreferences()) else throw it }
        .map { prefs -> prefs[ENTRIES].orEmpty().mapNotNull(::parseEntry).toMap() }

    suspend fun mark(key: String, completed: Boolean, nowMillis: Long = System.currentTimeMillis()) {
        try {
            context.completionDataStore.edit { prefs ->
                val kept = prefs[ENTRIES].orEmpty().mapNotNull(::parseEntry)
                    .filter { (k, at) -> k != key && nowMillis - at < KEEP_MILLIS }
                    .map { (k, at) -> "$k|$at" }
                prefs[ENTRIES] = if (completed) (kept + "$key|$nowMillis").toSet() else kept.toSet()
            }
        } catch (_: IOException) {
            // Không ghi được thì chỉ mất nhãn "đã quá hạn", việc đã tick vẫn được lưu ở database.
        }
    }
}

private fun parseEntry(entry: String): Pair<String, Long>? {
    val split = entry.lastIndexOf('|')
    if (split <= 0) return null
    val at = entry.substring(split + 1).toLongOrNull() ?: return null
    return entry.substring(0, split) to at
}
