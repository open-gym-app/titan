package com.titan.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.titan.core.data.backup.WorkManagerAutoBackupScheduler
import com.titan.core.data.repository.AutoBackupRepositoryImpl
import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.repository.AutoBackupRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton

/** Marks the [DataStore] holding the auto-backup schedule. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AutoBackupStore

/** The auto-backup store, its repository and the WorkManager scheduler. */
@Module
@InstallIn(SingletonComponent::class)
abstract class AutoBackupModule {

    @Binds
    @Singleton
    abstract fun bindAutoBackupRepository(impl: AutoBackupRepositoryImpl): AutoBackupRepository

    @Binds
    @Singleton
    abstract fun bindAutoBackupScheduler(impl: WorkManagerAutoBackupScheduler): AutoBackupScheduler

    companion object {

        /** The schedule's file, under `no_backup/`. The path is persisted. */
        private fun storeFile(context: Context): File =
            File(File(context.noBackupFilesDir, DATASTORE_DIRECTORY), "$STORE_NAME.preferences_pb")

        private const val STORE_NAME = "auto-backup"

        /** The store. An unreadable file starts over empty. */
        @Provides
        @Singleton
        @AutoBackupStore
        fun provideAutoBackupDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(ioDispatcher + SupervisorJob()),
                produceFile = { storeFile(context) },
            )
    }
}
