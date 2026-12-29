package com.titan.core.data.di

import com.titan.core.data.backup.WorkManagerAutoBackupScheduler
import com.titan.core.data.healthconnect.WorkManagerHealthConnectBackfillRunner
import com.titan.core.data.healthconnect.WorkManagerHealthConnectBodySyncScheduler
import com.titan.core.data.healthconnect.WorkManagerHealthConnectSyncScheduler
import com.titan.core.data.importer.WorkManagerHistoryImportRunner
import com.titan.core.domain.backup.AutoBackupScheduler
import com.titan.core.domain.healthconnect.HealthConnectBackfillRunner
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.healthconnect.HealthConnectSyncScheduler
import com.titan.core.domain.importer.HistoryImportRunner
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** The schedulers and runners over WorkManager. */
@Module
@InstallIn(SingletonComponent::class)
abstract class WorkerModule {

    @Binds
    @Singleton
    abstract fun bindAutoBackupScheduler(impl: WorkManagerAutoBackupScheduler): AutoBackupScheduler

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
    abstract fun bindHistoryImportRunner(impl: WorkManagerHistoryImportRunner): HistoryImportRunner
}
