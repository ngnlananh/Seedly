package com.seedly.app.di

import com.seedly.app.data.remote.FirestoreSyncDataSource
import com.seedly.app.data.remote.SyncRemoteDataSource
import com.seedly.app.data.repository.AccountOwnerStore
import com.seedly.app.data.repository.AuthPreferencesAccountOwnerStore
import com.seedly.app.data.repository.AuthRepositoryImpl
import com.seedly.app.data.repository.HabitRepositoryImpl
import com.seedly.app.data.repository.RoomSyncQueueRecorder
import com.seedly.app.data.repository.SyncQueueRecorder
import com.seedly.app.domain.repository.AuthRepository
import com.seedly.app.domain.repository.HabitRepository
import com.seedly.app.settings.SettingsRepository
import com.seedly.app.settings.SettingsSyncStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindHabitRepository(
        impl: HabitRepositoryImpl
    ): HabitRepository

    @Binds
    @Singleton
    abstract fun bindAuthRepository(
        impl: AuthRepositoryImpl
    ): AuthRepository

    @Binds
    @Singleton
    abstract fun bindSyncRemoteDataSource(
        impl: FirestoreSyncDataSource
    ): SyncRemoteDataSource

    @Binds
    @Singleton
    abstract fun bindSyncQueueRecorder(
        impl: RoomSyncQueueRecorder
    ): SyncQueueRecorder

    @Binds
    @Singleton
    abstract fun bindAccountOwnerStore(
        impl: AuthPreferencesAccountOwnerStore
    ): AccountOwnerStore

    @Binds
    @Singleton
    abstract fun bindSettingsSyncStore(
        impl: SettingsRepository
    ): SettingsSyncStore
}
