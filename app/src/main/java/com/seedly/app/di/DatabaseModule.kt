package com.seedly.app.di

import android.content.Context
import androidx.room.Room
import com.seedly.app.data.local.SeedlyDatabase
import com.seedly.app.data.local.dao.HabitDao
import com.seedly.app.data.local.dao.HabitLogDao
import com.seedly.app.data.local.dao.HabitScheduleDao
import com.seedly.app.data.local.dao.SyncQueueDao
import com.seedly.app.data.local.dao.XpTransactionDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideSeedlyDatabase(
        @ApplicationContext context: Context
    ): SeedlyDatabase {
        return Room.databaseBuilder(
            context,
            SeedlyDatabase::class.java,
            SeedlyDatabase.DATABASE_NAME
        ).addMigrations(
            SeedlyDatabase.MIGRATION_1_2,
            SeedlyDatabase.MIGRATION_2_3,
            SeedlyDatabase.MIGRATION_3_4,
            SeedlyDatabase.MIGRATION_4_5,
            SeedlyDatabase.MIGRATION_5_6
        ).build()
    }

    @Provides
    fun provideHabitDao(database: SeedlyDatabase): HabitDao {
        return database.habitDao()
    }

    @Provides
    fun provideHabitLogDao(database: SeedlyDatabase): HabitLogDao {
        return database.habitLogDao()
    }

    @Provides
    fun provideHabitScheduleDao(database: SeedlyDatabase): HabitScheduleDao {
        return database.habitScheduleDao()
    }

    @Provides
    fun provideTaskDao(database: SeedlyDatabase) = database.taskDao()

    @Provides
    fun provideSyncQueueDao(database: SeedlyDatabase): SyncQueueDao = database.syncQueueDao()

    @Provides
    fun provideXpTransactionDao(database: SeedlyDatabase) = database.xpTransactionDao()
}
