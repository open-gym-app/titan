package com.titan.core.data.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import androidx.work.workDataOf
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectBodyRecord
import com.titan.core.domain.healthconnect.HealthConnectBodyRemoval
import com.titan.core.domain.healthconnect.HealthConnectBodyWrite
import com.titan.core.domain.healthconnect.HealthConnectCalories
import com.titan.core.domain.healthconnect.HealthConnectCaloriesRecord
import com.titan.core.domain.healthconnect.HealthConnectHeartRate
import com.titan.core.domain.healthconnect.HealthConnectRecord
import com.titan.core.domain.healthconnect.HealthConnectSession
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import com.titan.core.domain.usecase.DeleteSessionFromHealthConnectUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * What the queued removal of a deleted session's records reports back to WorkManager, and the
 * input it is read from. Not the mapping `HealthConnectSyncWorkerTest` pins for a write: nothing
 * asks for a delete again, so it retries longer, and through a provider being updated.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class HealthConnectDeleteWorkerTest {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val healthConnect = DeletingHealthConnect()

    @Test
    fun `the session's records are deleted by its id and start, and that is a success`() {
        assertEquals(ListenableWorker.Result.success(), run())
        assertEquals(
            listOf("calories $SESSION_ID@$STARTED_AT", "session $SESSION_ID@$STARTED_AT"),
            healthConnect.deleted,
        )
    }

    @Test
    fun `its sets' records are read back over its start and finish, and deleted`() {
        healthConnect.setIds = setOf(70L)

        assertEquals(ListenableWorker.Result.success(), run())
        assertEquals(
            HealthConnectSetMetric.entries.map { "$it $SESSION_ID@$STARTED_AT..$FINISHED_AT" },
            healthConnect.setReads,
        )
        assertEquals(
            HealthConnectSetMetric.entries.map { "$it $SESSION_ID@$STARTED_AT [70]" } +
                listOf("calories $SESSION_ID@$STARTED_AT", "session $SESSION_ID@$STARTED_AT"),
            healthConnect.deleted,
        )
    }

    @Test
    fun `a delete that is not granted is a success, not a retry`() {
        healthConnect.granted = emptySet()

        assertEquals(ListenableWorker.Result.success(), run())
        assertTrue(healthConnect.deleted.isEmpty())
    }

    @Test
    fun `a delete the provider refuses for want of a grant is a success, not a retry`() {
        healthConnect.failure = SecurityException("WRITE_EXERCISE not granted")

        assertEquals(ListenableWorker.Result.success(), run())
    }

    @Test
    fun `a provider that throws is retried past a write's attempts, and dropped on the last`() {
        healthConnect.failure = IllegalStateException("the provider went away")

        assertEquals(ListenableWorker.Result.retry(), run(runAttemptCount = 0))
        assertEquals(
            ListenableWorker.Result.retry(),
            run(runAttemptCount = HealthConnectSyncWorker.MAX_RUN_ATTEMPTS - 1),
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            run(runAttemptCount = HealthConnectDeleteWorker.MAX_RUN_ATTEMPTS - 1),
        )
    }

    /** Sharing past workouts can hold the quota for hours; a delete dropped first is never asked again. */
    @Test
    fun `a rate limit is waited out past a delete's attempts, then dropped`() {
        healthConnect.failure = IllegalStateException("Rate limited request")

        assertEquals(
            ListenableWorker.Result.retry(),
            run(runAttemptCount = HealthConnectDeleteWorker.MAX_RUN_ATTEMPTS - 1),
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            run(runAttemptCount = HealthConnectDeleteWorker.MAX_RATE_LIMITED_ATTEMPTS - 1),
        )
    }

    @Test
    fun `a provider missing or being updated is retried, since the records are still there`() {
        healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED

        assertEquals(ListenableWorker.Result.retry(), run(runAttemptCount = 0))
        assertEquals(
            ListenableWorker.Result.failure(),
            run(runAttemptCount = HealthConnectDeleteWorker.MAX_RUN_ATTEMPTS - 1),
        )
        assertTrue(healthConnect.deleted.isEmpty())
    }

    @Test
    fun `a device that cannot run Health Connect is a success, not a retry`() {
        healthConnect.availability = HealthConnectAvailability.UNSUPPORTED

        assertEquals(ListenableWorker.Result.success(), run())
        assertTrue(healthConnect.deleted.isEmpty())
    }

    @Test
    fun `a request missing the session or its start is dropped without asking Health Connect`() {
        assertEquals(
            ListenableWorker.Result.failure(),
            run(
                workDataOf(
                    HealthConnectDeleteWorker.KEY_STARTED_AT to STARTED_AT,
                    HealthConnectDeleteWorker.KEY_FINISHED_AT to FINISHED_AT,
                ),
            ),
        )
        assertEquals(
            ListenableWorker.Result.failure(),
            run(
                workDataOf(
                    HealthConnectDeleteWorker.KEY_SESSION_ID to SESSION_ID,
                    HealthConnectDeleteWorker.KEY_FINISHED_AT to FINISHED_AT,
                ),
            ),
        )
        assertTrue(healthConnect.deleted.isEmpty())
    }

    @Test
    fun `a request queued without its finish still deletes, reading the sets' records back up to now`() {
        healthConnect.setIds = setOf(70L)
        val before = System.currentTimeMillis()

        val result = run(
            workDataOf(
                HealthConnectDeleteWorker.KEY_SESSION_ID to SESSION_ID,
                HealthConnectDeleteWorker.KEY_STARTED_AT to STARTED_AT,
            ),
        )

        assertEquals(ListenableWorker.Result.success(), result)
        val readUntil = healthConnect.setReads.first().substringAfter("..").toLong()
        assertTrue("read up to $readUntil", readUntil >= before)
        assertEquals("session $SESSION_ID@$STARTED_AT", healthConnect.deleted.last())
    }

    @Test
    fun `a session that started at the epoch is still deleted`() {
        val input = workDataOf(
            HealthConnectDeleteWorker.KEY_SESSION_ID to SESSION_ID,
            HealthConnectDeleteWorker.KEY_STARTED_AT to 0L,
            HealthConnectDeleteWorker.KEY_FINISHED_AT to 0L,
        )

        assertEquals(ListenableWorker.Result.success(), run(input))
        assertEquals("session $SESSION_ID@0", healthConnect.deleted.last())
    }

    private fun run(
        input: Data =
            workDataOf(
                HealthConnectDeleteWorker.KEY_SESSION_ID to SESSION_ID,
                HealthConnectDeleteWorker.KEY_STARTED_AT to STARTED_AT,
                HealthConnectDeleteWorker.KEY_FINISHED_AT to FINISHED_AT,
            ),
        runAttemptCount: Int = 0,
    ): ListenableWorker.Result {
        val delete = DeleteSessionFromHealthConnectUseCase(healthConnect)
        val worker = TestListenableWorkerBuilder<HealthConnectDeleteWorker>(context)
            .setInputData(input)
            .setRunAttemptCount(runAttemptCount)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker = HealthConnectDeleteWorker(appContext, workerParameters, delete)
                },
            )
            .build()
        return runBlocking { worker.doWork() }
    }

    /** Health Connect as the records deleted from it, as `"session 7@1000"`. */
    private class DeletingHealthConnect : HealthConnect {

        var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE
        var granted: Set<HealthConnectAccess> = HealthConnectAccess.entries.toSet()
        var failure: Throwable? = null
        val deleted = mutableListOf<String>()

        /** The set ids [readSetFigureIds] finds, for every figure alike. */
        var setIds: Set<Long> = emptySet()

        /** Every [readSetFigureIds] call, as `"DISTANCE 7@1000..2000"`. */
        val setReads = mutableListOf<String>()

        override suspend fun readSetFigureIds(
            metric: HealthConnectSetMetric,
            sessionId: Long,
            sessionStartedAt: Long,
            sessionEndedAt: Long,
        ): Set<Long> {
            failure?.let { throw it }
            setReads += "$metric $sessionId@$sessionStartedAt..$sessionEndedAt"
            return setIds
        }

        override suspend fun deleteSetFigures(
            metric: HealthConnectSetMetric,
            sessionId: Long,
            sessionStartedAt: Long,
            setIds: Set<Long>,
        ) {
            failure?.let { throw it }
            deleted += "$metric $sessionId@$sessionStartedAt ${setIds.sorted()}"
        }

        override suspend fun writeSetFigures(
            sessionId: Long,
            sessionStartedAt: Long,
            version: Long,
            figures: List<HealthConnectSetFigure>,
        ) = error("a delete never writes")

        override fun supportsSets(): Boolean = false

        override fun availability(): HealthConnectAvailability = availability

        override val permissions: Set<String> = emptySet()

        override suspend fun grantedAccess(): Set<HealthConnectAccess> = granted

        override suspend fun deleteCalories(
            sessionId: Long,
            startedAt: Long,
        ) {
            failure?.let { throw it }
            deleted += "calories $sessionId@$startedAt"
        }

        override suspend fun deleteSession(
            sessionId: Long,
            startedAt: Long,
        ) {
            failure?.let { throw it }
            deleted += "session $sessionId@$startedAt"
        }

        override suspend fun writeSession(
            sessionId: Long,
            version: Long,
            session: HealthConnectSession,
        ) = error("a delete never writes")

        override suspend fun readSessions(
            startedFrom: Long,
            startedUntil: Long,
        ): List<HealthConnectRecord> = error("a delete never reads")

        override suspend fun readCalories(
            from: Long,
            until: Long,
        ): List<HealthConnectCaloriesRecord> = error("a delete never reads")

        override suspend fun readHeartRate(
            from: Long,
            until: Long,
        ): HealthConnectHeartRate? = error("a delete never reads")

        override suspend fun writeCalories(
            sessionId: Long,
            version: Long,
            calories: HealthConnectCalories,
        ) = error("a delete never writes")

        override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) =
            error("a session delete never writes a body reading")

        override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) =
            error("a session delete never deletes a body reading")

        override suspend fun readBodyReadings(
            metric: HealthConnectBodyMetric,
            measuredFrom: Long,
            measuredUntil: Long,
        ): List<HealthConnectBodyRecord> = error("a delete never reads")

        override val canRevokeAccess: Boolean = true

        override suspend fun revokeAccess() = Unit
    }

    private companion object {
        const val SESSION_ID = 7L
        const val STARTED_AT = 1_000_000L
        const val FINISHED_AT = 4_600_000L
    }
}
