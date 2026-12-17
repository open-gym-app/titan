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

/**
 * Marks the [DataStore] holding the last version written to Health Connect, for
 * [AutoBackupStore]'s reason: `DataStore<Preferences>` is one type over any number of files.
 */
@Qualifier
@Retention(AnnotationRetention.BINARY)
annotation class HealthConnectVersionStore

/**
 * Health Connect (#54, #350, #357, #361, #362, #366): the client, the local side it is compared
 * against, the use cases built from them — a sync and an import each for sessions and for body
 * measurements, the removal of a deleted session's records, the read the recap makes when it
 * opens, and the sharing of past data the user starts from the Health Connect screen — the versions
 * the two syncs write under, and the WorkManager queues they run from.
 *
 * The use cases are provided here rather than in `SessionUseCaseModule` beside the finish and
 * the rename that ask for a sync, because they are this integration's and nothing else's — those
 * two take the queue as an argument, and find it in the graph wherever it is bound.
 */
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

    /** `@Singleton` for `HistoryImportRunnerModule`'s reason: it holds the lazily resolved `WorkManager`. */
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

        /**
         * The version store, under `no_backup/` beside the auto-backup schedule's, and for a
         * reason of the same kind: the versions it has to beat are the ones in this phone's
         * Health Connect, so a copy restored onto another phone would describe records that are
         * not there. As persisted a path as the key inside it.
         *
         * `@Singleton` for the auto-backup store's reason, and built through the factory for
         * `UserPreferencesModule`'s. A file that cannot be read starts over empty, which puts
         * the next version back on the clock.
         */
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
            // The removal of a deleted session's records, which a sync that wrote them while the
            // session was being deleted hands over when it cannot remove them itself.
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
