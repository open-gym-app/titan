package com.titan.core.data.healthconnect

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.SynchronousExecutor
import androidx.work.testing.WorkManagerTestInitHelper
import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The runner over a test WorkManager: one run at a time, carrying its request, and what the run's
 * record says read back as the screen's state — including the count of a run waiting to resume,
 * which only the journal still holds.
 *
 * The worker is `HealthConnectBackfillWorkerTest`'s subject; a stand-in takes its place here.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class WorkManagerHealthConnectBackfillRunnerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val workManager: WorkManager get() = WorkManager.getInstance(context)
    private val journal = HealthConnectBackfillJournal(context)
    private val runner = WorkManagerHealthConnectBackfillRunner(context, journal, Dispatchers.Unconfined)
    private val request = HealthConnectBackfillRequest(startedFrom = 1_000L, includeFileImports = true)

    @Before
    fun initialiseWorkManager() {
        behaviour = Behaviour.WAITS
        received = null
        WorkManagerTestInitHelper.initializeTestWorkManager(
            context,
            Configuration.Builder()
                .setExecutor(SynchronousExecutor())
                .setWorkerFactory(StandInFactory)
                .build(),
        )
    }

    @After
    fun closeWorkManager() {
        workManager.cancelAllWork().result.get()
        WorkManagerTestInitHelper.closeWorkDatabase()
    }

    @Test
    fun `with no run there is nothing to show`() =
        runBlocking {
            assertEquals(HealthConnectBackfillRun.None, current())
        }

    @Test
    fun `a run carries its request, and reports itself going before it has counted anything`() =
        runBlocking {
            runner.start(request)

            assertEquals(request, received)
            assertEquals(HealthConnectBackfillRun.Running(done = 0, total = 0, waiting = false), current())
        }

    @Test
    fun `a run publishing its count reports it`() =
        runBlocking {
            behaviour = Behaviour.PUBLISHES

            runner.start(request)

            assertEquals(HealthConnectBackfillRun.Running(done = 25, total = 140, waiting = false), current())
        }

    @Test
    fun `a second start while one runs starts nothing`() =
        runBlocking {
            runner.start(request)
            val first = runs().single().id

            runner.start(request.copy(startedFrom = 0L))

            assertEquals(listOf(first), runs().filterNot { it.state.isFinished }.map(WorkInfo::id))
        }

    @Test
    fun `a run waiting to resume says so, with the count its journal holds`() =
        runBlocking {
            behaviour = Behaviour.WAITS_OUT_A_RATE_LIMIT

            runner.start(request)

            assertEquals(HealthConnectBackfillRun.Running(done = 50, total = 140, waiting = true), current())
        }

    /** An attempt the system stopped at its time limit, or a process that died, is not Health Connect's doing. */
    @Test
    fun `a run resuming after an attempt that did not fail on Health Connect is not said to wait on it`() =
        runBlocking {
            behaviour = Behaviour.STOPPED_BETWEEN_BATCHES

            runner.start(request)

            assertEquals(HealthConnectBackfillRun.Running(done = 75, total = 140, waiting = false), current())
        }

    @Test
    fun `a run that finished reports how many it shared, and a new one replaces it`() =
        runBlocking {
            behaviour = Behaviour.FINISHES
            runner.start(request)
            assertEquals(HealthConnectBackfillRun.Completed(shared = 140), current())

            behaviour = Behaviour.WAITS
            runner.start(request.copy(includeFileImports = false))

            assertEquals(HealthConnectBackfillRun.Running(done = 0, total = 0, waiting = false), current())
            assertEquals(false, received?.includeFileImports)
        }

    @Test
    fun `a run that failed, or was cancelled, says so`() =
        runBlocking {
            behaviour = Behaviour.FAILS
            runner.start(request)
            assertEquals(HealthConnectBackfillRun.Failed, current())

            behaviour = Behaviour.WAITS
            runner.start(request)
            runner.cancel()
            assertEquals(HealthConnectBackfillRun.Cancelled, current())
        }

    @Test
    fun `work built by something else has no request`() {
        assertNull(HealthConnectBackfillWork.requestOf(androidx.work.Data.EMPTY))
    }

    /** What the runner reports right now; every executor here is synchronous. */
    private suspend fun current(): HealthConnectBackfillRun = runner.observe().first()

    private fun runs(): List<WorkInfo> =
        workManager.getWorkInfosForUniqueWork(HealthConnectBackfillWork.WORK_NAME).get()

    private enum class Behaviour { WAITS, PUBLISHES, WAITS_OUT_A_RATE_LIMIT, STOPPED_BETWEEN_BATCHES, FINISHES, FAILS }

    /** Stands in for `HealthConnectBackfillWorker`, doing what [behaviour] says. */
    class StandInWorker(
        context: Context,
        parameters: WorkerParameters,
    ) : CoroutineWorker(context, parameters) {
        override suspend fun doWork(): Result {
            received = HealthConnectBackfillWork.requestOf(inputData)
            return when (behaviour) {
                Behaviour.WAITS -> awaitCancellation()

                Behaviour.PUBLISHES -> {
                    setProgress(HealthConnectBackfillWork.progressOf(POSITION.copy(done = 25)))
                    awaitCancellation()
                }

                Behaviour.WAITS_OUT_A_RATE_LIMIT -> {
                    HealthConnectBackfillJournal(applicationContext)
                        .write(
                            id,
                            HealthConnectBackfillJournal.Entry(POSITION.copy(done = 50), stalled = 1, waiting = true),
                        )
                    Result.retry()
                }

                // What a batch leaves behind before the attempt is stopped, standing in for the stop.
                Behaviour.STOPPED_BETWEEN_BATCHES -> {
                    HealthConnectBackfillJournal(applicationContext)
                        .write(id, HealthConnectBackfillJournal.Entry(POSITION.copy(done = 75), stalled = 0))
                    Result.retry()
                }

                Behaviour.FINISHES -> Result.success(HealthConnectBackfillWork.completedOutput(140))

                Behaviour.FAILS -> Result.failure()
            }
        }
    }

    private object StandInFactory : WorkerFactory() {
        override fun createWorker(
            appContext: Context,
            workerClassName: String,
            workerParameters: WorkerParameters,
        ): ListenableWorker = StandInWorker(appContext, workerParameters)
    }

    companion object {

        @Volatile
        private var behaviour = Behaviour.WAITS

        /** The request the stand-in was last run with. */
        @Volatile
        private var received: HealthConnectBackfillRequest? = null

        private val POSITION = HealthConnectBackfillPosition(phase = HealthConnectBackfillPhase.WORKOUTS, total = 140)
    }
}
