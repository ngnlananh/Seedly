package com.seedly.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.seedly.app.data.local.converter.RoomConverters
import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(RoomConverters::class)
abstract class SeedlyDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao

    companion object {
        const val DATABASE_NAME = "seedly.db"
    }
}
