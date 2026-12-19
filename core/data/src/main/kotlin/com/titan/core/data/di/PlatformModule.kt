package com.titan.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.preferencesDataStoreFile
import com.titan.core.data.backup.AppBackupDirectory
import com.titan.core.data.healthconnect.DataStoreHealthConnectSetsConsent
import com.titan.core.data.healthconnect.DataStoreHealthConnectVersions
import com.titan.core.data.healthconnect.HealthConnectAdapter
import com.titan.core.data.notification.AndroidBackgroundRestTimer
import com.titan.core.data.notification.AndroidIdleSessionMonitor
import com.titan.core.data.notification.AndroidNotificationPermission
import com.titan.core.data.notification.AndroidNotifier
import com.titan.core.data.notification.AndroidProgressionAnnouncer
import com.titan.core.data.notification.AndroidReminderScheduler
import com.titan.core.data.notification.AppForegroundState
import com.titan.core.data.notification.ProcessForegroundState
import com.titan.core.data.notification.RestSkipRequestsImpl
import com.titan.core.data.time.ElapsedRealtimeTimeSource
import com.titan.core.domain.backup.BackupDirectory
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.Notifier
import com.titan.core.domain.notification.ProgressionAnnouncer
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.session.IdleSessionMonitor
import com.titan.core.domain.time.Clock
import com.titan.core.domain.timer.BackgroundRestTimer
import com.titan.core.domain.timer.RestSkipRequests
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import java.io.File
import javax.inject.Qualifier
import javax.inject.Singleton
import kotlin.time.TimeSource

/** Marks the dispatcher for work that blocks on IO. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class IoDispatcher

/** Marks the [DataStore] holding the user's settings. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class UserPreferencesStore

/** Marks the [DataStore] holding the auto-backup schedule. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class AutoBackupStore

/** Marks the [DataStore] holding the last version written to Health Connect. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class HealthConnectVersionStore

/** The directory DataStore uses under `filesDir`. */
const val DATASTORE_DIRECTORY = "datastore"

/** Binds [Clock.SYSTEM]. Apart from [PlatformModule] so a test can uninstall it alone. */
@Module
@InstallIn(SingletonComponent::class)
object ClockModule {

    @Provides
    fun provideClock(): Clock = Clock.SYSTEM
}

/** The device: files, stores, notifications, Health Connect, dispatchers and the rest timer's time source. */
@Module
@InstallIn(SingletonComponent::class)
abstract class PlatformModule {

    @Binds
    abstract fun bindBackupDirectory(impl: AppBackupDirectory): BackupDirectory

    @Binds
    abstract fun bindHealthConnect(impl: HealthConnectAdapter): HealthConnect

    @Binds
    abstract fun bindHealthConnectSetsConsent(impl: DataStoreHealthConnectSetsConsent): HealthConnectSetsConsent

    @Binds
    @Singleton
    abstract fun bindHealthConnectVersions(impl: DataStoreHealthConnectVersions): HealthConnectVersions

    @Binds
    @Singleton
    abstract fun bindNotifier(impl: AndroidNotifier): Notifier

    @Binds
    @Singleton
    abstract fun bindNotificationPermission(impl: AndroidNotificationPermission): NotificationPermission

    @Binds
    @Singleton
    abstract fun bindBackgroundRestTimer(impl: AndroidBackgroundRestTimer): BackgroundRestTimer

    @Binds
    @Singleton
    abstract fun bindIdleSessionMonitor(impl: AndroidIdleSessionMonitor): IdleSessionMonitor

    @Binds
    @Singleton
    abstract fun bindProgressionAnnouncer(impl: AndroidProgressionAnnouncer): ProgressionAnnouncer

    @Binds
    @Singleton
    abstract fun bindReminderScheduler(impl: AndroidReminderScheduler): ReminderScheduler

    @Binds
    @Singleton
    abstract fun bindRestSkipRequests(impl: RestSkipRequestsImpl): RestSkipRequests

    @Binds
    @Singleton
    abstract fun bindAppForegroundState(impl: ProcessForegroundState): AppForegroundState

    companion object {

        /** Renaming a store abandons what every install holds in it. */
        private const val USER_PREFERENCES = "user-preferences"
        private const val AUTO_BACKUP = "auto-backup"
        private const val HEALTH_CONNECT_VERSIONS = "health-connect-versions"

        @Provides
        fun provideTimeSource(): TimeSource = ElapsedRealtimeTimeSource

        @Provides
        @IoDispatcher
        fun provideIoDispatcher(): CoroutineDispatcher = Dispatchers.IO

        @Provides
        @Singleton
        @UserPreferencesStore
        fun provideUserPreferencesDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): DataStore<Preferences> = store(ioDispatcher) { context.preferencesDataStoreFile(USER_PREFERENCES) }

        @Provides
        @Singleton
        @AutoBackupStore
        fun provideAutoBackupDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): DataStore<Preferences> = store(ioDispatcher) { noBackupFile(context, AUTO_BACKUP) }

        @Provides
        @Singleton
        @HealthConnectVersionStore
        fun provideHealthConnectVersionDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): DataStore<Preferences> = store(ioDispatcher) { noBackupFile(context, HEALTH_CONNECT_VERSIONS) }

        /** The store at [file]. An unreadable file starts over empty. */
        private fun store(
            ioDispatcher: CoroutineDispatcher,
            file: () -> File,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(ioDispatcher + SupervisorJob()),
                produceFile = file,
            )

        /** The preferences file called [name] under `no_backup/`. */
        private fun noBackupFile(
            context: Context,
            name: String,
        ): File = File(File(context.noBackupFilesDir, DATASTORE_DIRECTORY), "$name.preferences_pb")
    }
}
