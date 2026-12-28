package com.seedly.app.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.seedly.app.data.local.converter.RoomConverters
import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.HabitScheduleDao
import com.seedly.app.data.local.dao.SyncQueueDao
import com.seedly.app.data.local.dao.TaskDao
import com.seedly.app.data.local.dao.XpTransactionDao
import com.seedly.app.data.local.entity.HabitEntity
import com.seedly.app.data.local.entity.HabitLogEntity
import com.seedly.app.data.local.entity.HabitScheduleEntity
import com.seedly.app.data.local.entity.SyncOperationEntity
import com.seedly.app.data.local.entity.TaskEntity
import com.seedly.app.data.local.entity.XpTransactionEntity

@Database(
    entities = [
        HabitEntity::class,
        HabitLogEntity::class,
        TaskEntity::class,
        HabitScheduleEntity::class,
        SyncOperationEntity::class,
        XpTransactionEntity::class
    ],
    version = 6,
    exportSchema = false
)
@TypeConverters(RoomConverters::class)
abstract class SeedlyDatabase : RoomDatabase() {
    abstract fun habitDao(): HabitDao
    abstract fun habitLogDao(): HabitLogDao
    abstract fun taskDao(): TaskDao
    abstract fun habitScheduleDao(): HabitScheduleDao
    abstract fun syncQueueDao(): SyncQueueDao
    abstract fun xpTransactionDao(): XpTransactionDao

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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN completedAt INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS habit_schedules (" +
                            "habitId TEXT NOT NULL, " +
                            "effectiveFrom INTEGER NOT NULL, " +
                            "weekdays TEXT NOT NULL, " +
                            "PRIMARY KEY(habitId, effectiveFrom))"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE tasks ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE tasks SET updatedAt = COALESCE(completedAt, createdAt)")
                db.execSQL("ALTER TABLE tasks ADD COLUMN isSynced INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE habit_schedules ADD COLUMN updatedAt INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS sync_queue (
                        entityType TEXT NOT NULL,
                        entityId TEXT NOT NULL,
                        operation TEXT NOT NULL,
                        updatedAt INTEGER NOT NULL,
                        PRIMARY KEY(entityType, entityId)
                    )
                    """.trimIndent()
                )
            }
        }

        /** Thêm bảng giao dịch XP. Dữ liệu cũ giữ nguyên. */
        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS xp_transactions (" +
                        "id TEXT NOT NULL, " +
                        "source TEXT NOT NULL, " +
                        "activityId TEXT NOT NULL, " +
                        "amount INTEGER NOT NULL, " +
                        "date TEXT NOT NULL, " +
                        "createdAt INTEGER NOT NULL, " +
                        "status TEXT NOT NULL, " +
                        "PRIMARY KEY(id))"
                )
            }
        }
    }
}
