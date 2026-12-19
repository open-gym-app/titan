package com.titan.core.data.backup

import android.content.Context
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.titan.core.data.worker.BackupWorker
import com.titan.core.domain.backup.AutoBackupScheduler
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The weekly backup as unique periodic work, run while charging and idle. Scheduling it again keeps the work already
 * enqueued.
 */
@Singleton
class WorkManagerAutoBackupScheduler @Inject constructor(@param:ApplicationContext private val context: Context) :
    AutoBackupScheduler {

    private val workManager: WorkManager by lazy { WorkManager.getInstance(context) }

    override fun schedule() {
        workManager.enqueueUniquePeriodicWork(WORK_NAME, ExistingPeriodicWorkPolicy.KEEP, request())
    }

    override fun cancel() {
        workManager.cancelUniqueWork(WORK_NAME)
    }

    private fun request(): PeriodicWorkRequest =
        PeriodicWorkRequestBuilder<BackupWorker>(INTERVAL_DAYS, TimeUnit.DAYS)
            .setConstraints(
                Constraints.Builder()
                    .setRequiresCharging(true)
                    .setRequiresDeviceIdle(true)
                    .setRequiresBatteryNotLow(true)
                    .build(),
            )
            .build()

    companion object {

        /** Persisted by WorkManager. */
        const val WORK_NAME: String = "auto-backup"

        private const val INTERVAL_DAYS = 7L
    }
}
