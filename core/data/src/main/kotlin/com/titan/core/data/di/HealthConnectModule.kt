package com.titan.core.data.di

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.emptyPreferences
import com.titan.core.data.healthconnect.DataStoreHealthConnectSetsConsent
import com.titan.core.data.healthconnect.DataStoreHealthConnectVersions
import com.titan.core.data.healthconnect.HealthConnectAdapter
import com.titan.core.data.healthconnect.WorkManagerHealthConnectBackfillRunner
import com.titan.core.data.healthconnect.WorkManagerHealthConnectBodySyncScheduler
import com.titan.core.data.healthconnect.WorkManagerHealthConnectSyncScheduler
import com.titan.core.data.repository.HealthConnectSessionRepositoryImpl
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectBackfillRunner
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectVersions
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.HealthConnectSessionRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.BackfillHealthConnectUseCase
import com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase
import com.titan.core.domain.usecase.ImportBodyFromHealthConnectUseCase
import com.titan.core.domain.usecase.ImportFromHealthConnectUseCase
import com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import com.titan.core.domain.usecase.SyncToHealthConnectUseCase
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

/** Marks the [DataStore] holding the last version written to Health Connect. */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class HealthConnectVersionStore

/** Health Connect: the client, the use cases over it, the version store and the WorkManager queues. */
@Module
@InstallIn(SingletonComponent::class)
abstract class HealthConnectModule {

    @Binds
    abstract fun bindHealthConnect(impl: HealthConnectAdapter): HealthConnect

    @Binds
    abstract fun bindHealthConnectSetsConsent(impl: DataStoreHealthConnectSetsConsent): HealthConnectSetsConsent

    @Binds
    abstract fun bindHealthConnectSyncScheduler(impl: WorkManagerHealthConnectSyncScheduler): HealthConnectSyncScheduler

    @Binds
    abstract fun bindHealthConnectBodySyncScheduler(
        impl: WorkManagerHealthConnectBodySyncScheduler,
    ): HealthConnectBodySyncScheduler

    @Binds
    @Singleton
    abstract fun bindHealthConnectBackfillRunner(
        impl: WorkManagerHealthConnectBackfillRunner,
    ): HealthConnectBackfillRunner

    @Binds
    @Singleton
    abstract fun bindHealthConnectVersions(impl: DataStoreHealthConnectVersions): HealthConnectVersions

    @Binds
    abstract fun bindHealthConnectSessionRepository(
        impl: HealthConnectSessionRepositoryImpl,
    ): HealthConnectSessionRepository

    companion object {

        /** The version store, under `no_backup/`. An unreadable file starts the sequence over at the clock. */
        @Provides
        @Singleton
        @HealthConnectVersionStore
        fun provideHealthConnectVersionDataStore(
            @ApplicationContext context: Context,
            @IoDispatcher ioDispatcher: CoroutineDispatcher,
        ): DataStore<Preferences> =
            PreferenceDataStoreFactory.create(
                corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
                scope = CoroutineScope(ioDispatcher + SupervisorJob()),
                produceFile = {
                    File(File(context.noBackupFilesDir, DATASTORE_DIRECTORY), "$VERSION_STORE_NAME.preferences_pb")
                },
            )

        private const val VERSION_STORE_NAME = "health-connect-versions"

        @Provides
        fun provideSyncToHealthConnectUseCase(
            healthConnect: HealthConnect,
            sessions: HealthConnectSessionRepository,
            versions: HealthConnectVersions,
            setsConsent: HealthConnectSetsConsent,
            clock: Clock,
            removals: HealthConnectSyncScheduler,
        ): SyncToHealthConnectUseCase =
            SyncToHealthConnectUseCase(healthConnect, sessions, versions, setsConsent, clock, removals)

        @Provides
        fun provideDeleteSessionFromHealthConnectUseCase(
            healthConnect: HealthConnect,
        ): DeleteSessionFromHealthConnectUseCase = DeleteSessionFromHealthConnectUseCase(healthConnect)

        @Provides
        fun provideImportFromHealthConnectUseCase(
            healthConnect: HealthConnect,
            sessions: HealthConnectSessionRepository,
            clock: Clock,
        ): ImportFromHealthConnectUseCase = ImportFromHealthConnectUseCase(healthConnect, sessions, clock)

        @Provides
        fun provideReadSessionFromHealthConnectUseCase(
            healthConnect: HealthConnect,
            sessions: HealthConnectSessionRepository,
            healthConnectSync: HealthConnectSyncScheduler,
        ): ReadSessionFromHealthConnectUseCase =
            ReadSessionFromHealthConnectUseCase(healthConnect, sessions, healthConnectSync)

        @Provides
        fun provideSyncBodyToHealthConnectUseCase(
            healthConnect: HealthConnect,
            measurements: BodyMeasurementRepository,
            versions: HealthConnectVersions,
        ): SyncBodyToHealthConnectUseCase = SyncBodyToHealthConnectUseCase(healthConnect, measurements, versions)

        @Provides
        fun provideBackfillHealthConnectUseCase(
            healthConnect: HealthConnect,
            sessions: HealthConnectSessionRepository,
            measurements: BodyMeasurementRepository,
            syncSession: SyncToHealthConnectUseCase,
            syncBody: SyncBodyToHealthConnectUseCase,
        ): BackfillHealthConnectUseCase =
            BackfillHealthConnectUseCase(healthConnect, sessions, measurements, syncSession, syncBody)

        @Provides
        fun provideImportBodyFromHealthConnectUseCase(
            healthConnect: HealthConnect,
            measurements: BodyMeasurementRepository,
            clock: Clock,
        ): ImportBodyFromHealthConnectUseCase = ImportBodyFromHealthConnectUseCase(healthConnect, measurements, clock)
    }
}
