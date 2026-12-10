package com.titan.core.data.healthconnect

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.Worker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.titan.core.data.worker.HealthConnectDeleteWorker
import com.titan.core.data.worker.HealthConnectSyncWorker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What a sync request hands WorkManager: one write per session, carrying its id, waiting on
 * nothing — and what a delete request hands it: one removal, carrying the id and the start.
 *
 * Work with no constraints runs the moment the test WorkManager is given it, so what is asserted
 * is what *ran* — through stand-in workers that record what they were handed. The real workers'
 * mapping of outcomes is `HealthConnectSyncWorkerTest`'s and `HealthConnectDeleteWorkerTest`'s
 * subject.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class WorkManagerHealthConnectSyncSchedulerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val workManager: WorkManager get() = WorkManager.getInstance(context)
    private val scheduler = WorkManagerHealthConnectSyncScheduler(context)

    /** The session ids the stand-in sync worker was run for, in order. */
    private val ran = mutableListOf<Long>()

    /** What the stand-in delete worker was run for, as `sessionId to startedAt`, in order. */
    private val deleted = mutableListOf<Pair<Long, Long>>()

    /** The finish each removal in [deleted] carried, in the same order. */
    private val deletedFinishes = mutableListOf<Long>()

    @Before
    fun initialiseWorkManager() {
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder()
                // Synchronous, and a plain `Worker` below rather than a coroutine one, so the
                // work has finished by the time the request returns.
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(RecordingWorkerFactory())
                .build(),
        )
    }

    @Test
    fun `a request runs one write for that session, waiting on nothing`() {
        scheduler.requestSync(7L)

        assertEquals(listOf(7L), ran)
        val work = workFor(7L).single()
        assertEquals(WorkInfo.State.SUCCEEDED, work.state)
        assertFalse(work.constraints.requiresCharging())
        assertFalse(work.constraints.requiresDeviceIdle())
        assertFalse(work.constraints.requiresBatteryNotLow())
        assertFalse(work.constraints.requiresStorageNotLow())
    }

    @Test
    fun `requests for different sessions are kept apart`() {
        scheduler.requestSync(7L)
        scheduler.requestSync(8L)

        assertEquals(listOf(7L, 8L), ran)
        assertEquals(1, workFor(7L).size)
        assertEquals(1, workFor(8L).size)
    }

    @Test
    fun `a session can be written again after its first write has run`() {
        // A rename after the finish's write: the unique name must not swallow the second.
        scheduler.requestSync(7L)
        scheduler.requestSync(7L)

        assertEquals(listOf(7L, 7L), ran)
    }

    @Test
    fun `a delete runs one removal carrying the session's id, start and finish, waiting on nothing`() {
        scheduler.requestDelete(7L, startedAt = 1_000L, finishedAt = 3_601_000L)

        assertEquals(listOf(7L to 1_000L), deleted)
        assertEquals(listOf(3_601_000L), deletedFinishes)
        assertTrue(ran.isEmpty())
        val work = deleteWorkFor(7L, 1_000L).single()
        assertEquals(WorkInfo.State.SUCCEEDED, work.state)
        assertFalse(work.constraints.requiresCharging())
        assertFalse(work.constraints.requiresDeviceIdle())
    }

    @Test
    fun `a second delete of the same session runs the removal again`() {
        // A sync that wrote the records while the session was being deleted hands their removal
        // over again, and the unique name must not swallow it.
        scheduler.requestDelete(7L, startedAt = 1_000L, finishedAt = 3_601_000L)
        scheduler.requestDelete(7L, startedAt = 1_000L, finishedAt = 3_601_000L)

        assertEquals(listOf(7L to 1_000L, 7L to 1_000L), deleted)
    }

    @Test
    fun `a delete is not under the session's sync name, so a later sync cannot replace it`() {
        assertNotEquals(
            WorkManagerHealthConnectSyncScheduler.workNameFor(7L),
            WorkManagerHealthConnectSyncScheduler.deleteWorkNameFor(7L, 1_000L),
        )
        // The same id given out again, to a session that started later, is another removal.
        assertNotEquals(
            WorkManagerHealthConnectSyncScheduler.deleteWorkNameFor(7L, 1_000L),
            WorkManagerHealthConnectSyncScheduler.deleteWorkNameFor(7L, 2_000L),
        )
        scheduler.requestDelete(7L, startedAt = 1_000L, finishedAt = 3_601_000L)
        scheduler.requestSync(7L)

        assertEquals(WorkInfo.State.SUCCEEDED, deleteWorkFor(7L, 1_000L).single().state)
        assertEquals(listOf(7L), ran)
    }

    private fun deleteWorkFor(
        sessionId: Long,
        startedAt: Long,
    ): List<WorkInfo> =
        workManager
            .getWorkInfosForUniqueWork(WorkManagerHealthConnectSyncScheduler.deleteWorkNameFor(sessionId, startedAt))
            .get()

    private fun workFor(sessionId: Long): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(WorkManagerHealthConnectSyncScheduler.workNameFor(sessionId)).get()

    /** Builds a worker that records what it was handed and succeeds, in place of the real ones. */
    private inner class RecordingWorkerFactory : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ): ListenableWorker =
            when (workerClassName) {
                HealthConnectSyncWorker::class.java.name -> object : Worker(appContext, workerParameters) {
                    override fun doWork(): Result {
                        ran += inputData.getLong(HealthConnectSyncWorker.KEY_SESSION_ID, 0L)
                        return Result.success()
                    }
                }

                HealthConnectDeleteWorker::class.java.name -> object : Worker(appContext, workerParameters) {
                    override fun doWork(): Result {
                        deleted += inputData.getLong(HealthConnectDeleteWorker.KEY_SESSION_ID, 0L) to
                            inputData.getLong(HealthConnectDeleteWorker.KEY_STARTED_AT, -1L)
                        deletedFinishes += inputData.getLong(HealthConnectDeleteWorker.KEY_FINISHED_AT, -1L)
                        return Result.success()
                    }
                }

                else -> error("no worker of $workerClassName is enqueued here")
            }
    }
}
