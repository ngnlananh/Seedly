package com.seedly.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.seedly.app.data.local.converter.RoomConverters
import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.TaskEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        TaskEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(RoomConverters::class)
abstract class SeedlyDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun taskDao(): TaskDao

    companion object {
        const val DATABASE_NAME = "seedly.db"

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE habits ADD COLUMN startDay INTEGER")
                db.execSQL(
                    """
                    CREATE TABLE tasks (
                        id TEXT NOT NULL PRIMARY KEY,
                        title TEXT NOT NULL,
                        dueDay INTEGER NOT NULL,
                        dueTimeMinutes INTEGER,
                        priority INTEGER NOT NULL,
                        reminderTimeMinutes INTEGER,
                        isCompleted INTEGER NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX index_tasks_createdAt ON tasks (createdAt)")
            }
        }
    }
}
