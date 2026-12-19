package com.titan.core.data.backup

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.concurrent.TimeUnit

/** What the scheduler actually enqueues, read back off WorkManager's own store. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class WorkManagerAutoBackupSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val workManager: WorkManager get() = WorkManager.getInstance(context)
    private val scheduler = WorkManagerAutoBackupScheduler(context)

    @Before
    fun initialiseWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder().setExecutor(SynchronousExecutor()).build(),
        )
    }

    /** Closes the test WorkManager's database, which every `initialiseWorkManager` opens afresh. */
    @After
    fun closeWorkManager() {
        WorkManagerTestInitHelper.closeWorkDatabase()
    }

    @Test
    fun `turning it on enqueues one weekly job`() {
        scheduler.schedule()

        val work = enqueued()
        assertEquals(1, work.size)
        assertEquals(WorkInfo.State.ENQUEUED, work.single().state)
        assertEquals(
            TimeUnit.DAYS.toMillis(7),
            work.single().periodicityInfo?.repeatIntervalMillis,
        )
    }

    @Test
    fun `the job waits for a charging, idle phone with battery to spare`() {
        scheduler.schedule()

        val constraints = enqueued().single().constraints
        assertTrue(constraints.requiresCharging())
        assertTrue(constraints.requiresDeviceIdle())
        assertTrue(constraints.requiresBatteryNotLow())
        assertEquals(NetworkType.NOT_REQUIRED, constraints.requiredNetworkType)
    }

    @Test
    fun `scheduling again keeps the schedule that is already running`() {
        scheduler.schedule()
        val first = enqueued().single().id

        scheduler.schedule()

        val work = enqueued()
        assertEquals(1, work.size)
        assertEquals(first, work.single().id)
    }

    @Test
    fun `turning it off cancels the work`() {
        scheduler.schedule()

        scheduler.cancel()

        assertTrue(enqueued().all { it.state == WorkInfo.State.CANCELLED })
    }

    @Test
    fun `cancelling nothing is not an error`() {
        scheduler.cancel()

        assertFalse(enqueued().any { it.state == WorkInfo.State.ENQUEUED })
    }

    private fun enqueued(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(WorkManagerAutoBackupScheduler.WORK_NAME).get()
}
