package com.seedly.app.data.local.converter

import androidx.room.TypeConverter

/**
 * Room type converters for persisting collection types.
 */
class RoomConverters {

    @TypeConverter
    fun fromIntList(days: List<Int>): String {
        return days.joinToString(separator = ",")
    }

    @TypeConverter
    fun toIntList(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        return raw.split(",").mapNotNull { it.trim().toIntOrNull() }
    }
}
