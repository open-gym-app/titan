package com.titan.core.data.worker

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import androidx.work.WorkerFactory
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.session
import com.titan.core.data.healthconnect.HealthConnectBackfillJournal
import com.titan.core.data.healthconnect.HealthConnectBackfillWork
import com.titan.core.data.mapper.BodyMeasurementMapper
import com.titan.core.data.mapper.SessionMapper
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.BodyMeasurementRepositoryImpl
import com.titan.core.data.repository.HealthConnectSessionRepositoryImpl
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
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
import com.titan.core.domain.healthconnect.HealthConnectSetsConsent
import com.titan.core.domain.usecase.BackfillHealthConnectUseCase
import com.titan.core.domain.usecase.SyncBodyToHealthConnectUseCase
import com.titan.core.domain.usecase.SyncToHealthConnectUseCase
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.util.UUID

/**
 * The run sharing past data, from the worker down to a real SQLite and a Health Connect that keeps
 * one record per client record id, as the provider does — so "no duplicates" is checked on what
 * Health Connect would hold, not on what was asked of it.
 *
 * Batches are two rows here, so a handful of sessions crosses several of them.
 */
class HealthConnectBackfillWorkerTest : RoomTestBase() {

    private val context: Context = ApplicationProvider.getApplicationContext()
    private val healthConnect = UpsertingHealthConnect()
    private val journal by lazy { HealthConnectBackfillJournal(context) }
    private val everything = HealthConnectBackfillRequest(startedFrom = 0L, includeFileImports = false)

    private val backfill by lazy {
        val sessions = HealthConnectSessionRepositoryImpl(
            db.workoutSessionDao(),
            db.workoutSetDao(),
            db.deletedHealthConnectSessionDao(),
            SessionMapper(),
            WorkoutSetMapper(),
        )
        val measurements = BodyMeasurementRepositoryImpl(db.bodyMeasurementDao(), BodyMeasurementMapper())
        BackfillHealthConnectUseCase(
            healthConnect = healthConnect,
            sessions = sessions,
            measurements = measurements,
            syncSession = SyncToHealthConnectUseCase(
                healthConnect,
                sessions,
                { it },
                NoBackfillSetsConsent,
                clock = { NOW },
            ),
            syncBody = SyncBodyToHealthConnectUseCase(healthConnect, measurements) { it },
            batchSize = 2,
        )
    }

    private suspend fun seed(
        sessions: Int,
        fromFiles: Int = 0,
        weighIns: Int = 0,
    ) {
        repeat(sessions + fromFiles) { index ->
            val start = (index + 1) * DAY
            db.workoutSessionDao().insert(
                session(
                    isInProgress = false,
                    createdAt = start,
                    lastActiveAt = start + HOUR,
                    completedAt = start + HOUR,
                )
                    .copy(importedFromFile = index >= sessions),
            )
        }
        db.workoutSessionDao().insert(
            session(
                isInProgress = false,
                createdAt = 90 * DAY,
                lastActiveAt = 90 * DAY + HOUR,
                completedAt = 90 * DAY + HOUR,
                healthConnectId = "watch-run",
                healthConnectActivity = "RUNNING",
            ),
        )
        repeat(weighIns) { index ->
            val at = (index + 1) * DAY + 1
            db.bodyMeasurementDao().insert(BodyMeasurementEntity(weight = 80_000_000, createdAt = at, updatedAt = at))
        }
    }

    @Test
    fun `a run shares every workout and weigh-in once, and says how many`() =
        runBlocking {
            seed(sessions = 5, fromFiles = 2, weighIns = 3)

            val result = run()

            assertEquals(ListenableWorker.Result.success(HealthConnectBackfillWork.completedOutput(8)), result)
            assertEquals(5, healthConnect.sessions.size)
            assertEquals(3, healthConnect.weights.size)
            assertNull(journal.read(RUN))
        }

    @Test
    fun `file imports go when the user asks for them, and Health Connect's own never`() =
        runBlocking {
            seed(sessions = 2, fromFiles = 2)

            run(request = everything.copy(includeFileImports = true))

            assertEquals(4, healthConnect.sessions.size)
            // The session imported from Health Connect started on day 90.
            assertTrue(healthConnect.sessions.none { it.endsWith("-${90 * DAY}") })
        }

    @Test
    fun `running it again adds nothing`() =
        runBlocking {
            seed(sessions = 5, weighIns = 3)
            run()
            val first = healthConnect.allKeys()

            run(id = UUID.randomUUID())

            assertEquals(first, healthConnect.allKeys())
            assertEquals(5, healthConnect.sessions.size)
        }

    @Test
    fun `a rate limit is waited out, not a failure, and the next attempt carries on from where it stopped`() =
        runBlocking {
            seed(sessions = 5)
            // The fourth session write is refused: two full batches of two are in, then the limit.
            healthConnect.failOnSessionWrite(4, IllegalStateException("Rate limited request"))

            assertEquals(ListenableWorker.Result.retry(), run())
            val stored = journal.read(RUN)
            assertNotNull(stored)
            assertEquals(3, stored!!.position.done)
            // The screen says the run is waiting on Health Connect until the next attempt starts.
            assertTrue(stored.waiting)

            healthConnect.sessionWrites = 0
            assertEquals(
                ListenableWorker.Result.success(HealthConnectBackfillWork.completedOutput(5)),
                run(attempt = 1),
            )
            // Resumed: only the two left were written by the second attempt.
            assertEquals(2, healthConnect.sessionWrites)
            assertEquals(5, healthConnect.sessions.size)
        }

    @Test
    fun `a run killed part way leaves no duplicates, and resuming it finishes the job`() =
        runBlocking {
            seed(sessions = 5, weighIns = 2)
            healthConnect.failOnSessionWrite(4, CancellationException("process gone"))

            var killed = false
            try {
                run()
            } catch (_: CancellationException) {
                killed = true
            }
            assertTrue(killed)

            run(attempt = 1)

            assertEquals(5, healthConnect.sessions.size)
            assertEquals(2, healthConnect.weights.size)
        }

    @Test
    fun `a run stopped by the user and started again finishes the job with nothing twice`() =
        runBlocking {
            seed(sessions = 5)
            healthConnect.failOnSessionWrite(3, CancellationException("stopped"))
            runCatching { run() }

            // A new run is a new piece of work, with nothing to resume: it starts at the top.
            run(id = UUID.randomUUID())

            assertEquals(5, healthConnect.sessions.size)
        }

    @Test
    fun `access taken back ends the run as a failure at once`() =
        runBlocking {
            seed(sessions = 3)
            healthConnect.failOnSessionWrite(1, SecurityException("WRITE_EXERCISE revoked"))

            assertEquals(ListenableWorker.Result.failure(), run())
            assertNull(journal.read(RUN))
        }

    /**
     * On Android 13 and below a provider being updated reads as missing while the update lasts, so
     * the run waits for it rather than ending; one that stays missing is given up as any provider
     * that keeps failing is.
     */
    @Test
    fun `Health Connect reported missing is retried, not a refusal`() =
        runBlocking {
            seed(sessions = 3)
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED

            assertEquals(ListenableWorker.Result.retry(), run())
            healthConnect.availability = HealthConnectAvailability.AVAILABLE
            assertEquals(
                ListenableWorker.Result.success(HealthConnectBackfillWork.completedOutput(3)),
                run(attempt = 1),
            )

            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
            val stillMissing = UUID.randomUUID()
            assertEquals(ListenableWorker.Result.retry(), run(id = stillMissing))
            assertEquals(ListenableWorker.Result.retry(), run(id = stillMissing, attempt = 1))
            assertEquals(ListenableWorker.Result.failure(), run(id = stillMissing, attempt = 2))
        }

    @Test
    fun `nothing writable is a failure before anything is counted`() =
        runBlocking {
            healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)

            assertEquals(ListenableWorker.Result.failure(), run())
        }

    @Test
    fun `a provider that keeps failing is given up after three attempts that wrote nothing`() =
        runBlocking {
            seed(sessions = 3)
            healthConnect.failure = IOException("the provider went away")

            assertEquals(ListenableWorker.Result.retry(), run())
            assertEquals(ListenableWorker.Result.retry(), run(attempt = 1))
            assertEquals(ListenableWorker.Result.failure(), run(attempt = 2))
            assertNull(journal.read(RUN))
        }

    @Test
    fun `an attempt that wrote a row before failing is not counted as one that stalled`() =
        runBlocking {
            seed(sessions = 5)
            // The first attempt gets one session in, then the provider fails.
            healthConnect.failOnSessionWrite(2, IOException("the provider restarted"))
            assertEquals(ListenableWorker.Result.retry(), run())
            assertEquals(0, journal.read(RUN)!!.stalled)

            // From here it writes nothing: three attempts in a row that stalled, then given up.
            healthConnect.failure = IOException("the provider went away")
            assertEquals(ListenableWorker.Result.retry(), run(attempt = 1))
            assertEquals(ListenableWorker.Result.retry(), run(attempt = 2))
            assertEquals(ListenableWorker.Result.failure(), run(attempt = 3))
        }

    @Test
    fun `a rate limit is waited out for much longer than a failure`() =
        runBlocking {
            seed(sessions = 3)
            healthConnect.failure = IllegalStateException("quota exceeded")

            repeat(HealthConnectBackfillWorker.MAX_RATE_LIMITED_ATTEMPTS - 1) { attempt ->
                assertEquals(ListenableWorker.Result.retry(), run(attempt = attempt))
            }
            assertEquals(
                ListenableWorker.Result.failure(),
                run(attempt = HealthConnectBackfillWorker.MAX_RATE_LIMITED_ATTEMPTS - 1),
            )
        }

    @Test
    fun `a run that cannot begin is retried, or waited out, or dropped`() =
        runBlocking {
            healthConnect.grantFailure = IOException("no answer")
            assertEquals(ListenableWorker.Result.retry(), run())
            assertEquals(
                ListenableWorker.Result.failure(),
                run(attempt = HealthConnectBackfillWorker.MAX_STALLED_ATTEMPTS - 1),
            )

            healthConnect.grantFailure = IllegalStateException("Rate limited request")
            assertEquals(
                ListenableWorker.Result.retry(),
                run(attempt = HealthConnectBackfillWorker.MAX_STALLED_ATTEMPTS - 1),
            )
            assertEquals(
                ListenableWorker.Result.failure(),
                run(attempt = HealthConnectBackfillWorker.MAX_RATE_LIMITED_ATTEMPTS - 1),
            )
        }

    @Test
    fun `work with no request is dropped without asking Health Connect`() =
        runBlocking {
            assertEquals(ListenableWorker.Result.failure(), run(request = null))
            assertTrue(healthConnect.allKeys().isEmpty())
        }

    private suspend fun run(
        request: HealthConnectBackfillRequest? = everything,
        id: UUID = RUN,
        attempt: Int = 0,
    ): ListenableWorker.Result {
        val worker = TestListenableWorkerBuilder<HealthConnectBackfillWorker>(context)
            .setId(id)
            .setInputData(request?.let(HealthConnectBackfillWork::inputOf) ?: androidx.work.Data.EMPTY)
            .setRunAttemptCount(attempt)
            .setWorkerFactory(
                object : WorkerFactory() {
                    override fun createWorker(
                        appContext: Context,
                        workerClassName: String,
                        workerParameters: WorkerParameters,
                    ): ListenableWorker =
                        HealthConnectBackfillWorker(
                            appContext,
                            workerParameters,
                            backfill,
                            journal,
                            Dispatchers.Unconfined,
                        )
                },
            )
            .build()
        return worker.doWork()
    }

    /**
     * Health Connect as the records it holds, one per client record id: a write under a key already
     * held replaces it. Session records are keyed by session id and start, as the adapter's client
     * record id is; weights by measurement id and time.
     */
    private class UpsertingHealthConnect : HealthConnect {

        var granted: Set<HealthConnectAccess> = setOf(
            HealthConnectAccess.WRITE_EXERCISE,
            HealthConnectAccess.WRITE_WEIGHT,
        )
        var failure: Throwable? = null
        var grantFailure: Throwable? = null
        val sessions = mutableSetOf<String>()
        val weights = mutableSetOf<String>()

        /** How many session writes have been asked for, landed or not. */
        var sessionWrites = 0
        private var failingWrite: Pair<Int, Throwable>? = null

        /** Fails the [number]th session write from now with [failure], once. */
        fun failOnSessionWrite(
            number: Int,
            failure: Throwable,
        ) {
            sessionWrites = 0
            failingWrite = number to failure
        }

        fun allKeys(): Set<String> = sessions + weights

        var availability: HealthConnectAvailability = HealthConnectAvailability.AVAILABLE

        override fun supportsSets(): Boolean = false

        override fun availability(): HealthConnectAvailability = availability

        override val permissions: Set<String> = emptySet()

        override suspend fun grantedAccess(): Set<HealthConnectAccess> {
            grantFailure?.let { throw it }
            return granted
        }

        override suspend fun writeSession(
            sessionId: Long,
            version: Long,
            session: HealthConnectSession,
        ) {
            failure?.let { throw it }
            sessionWrites++
            failingWrite?.let { (number, thrown) ->
                if (sessionWrites == number) {
                    failingWrite = null
                    throw thrown
                }
            }
            sessions += "session-$sessionId-${session.startedAt}"
        }

        // No figure on these sessions, so the calories write is a removal of nothing.
        override suspend fun deleteCalories(
            sessionId: Long,
            startedAt: Long,
        ) = Unit

        override suspend fun writeCalories(
            sessionId: Long,
            version: Long,
            calories: HealthConnectCalories,
        ) = error("the seeded sessions have no calories")

        override suspend fun deleteSession(
            sessionId: Long,
            startedAt: Long,
        ) = error("no session is deleted while it is shared here")

        override suspend fun writeSetFigures(
            sessionId: Long,
            sessionStartedAt: Long,
            version: Long,
            figures: List<HealthConnectSetFigure>,
        ) = error("the seeded sessions have no cardio sets")

        override suspend fun readSetFigureIds(
            metric: HealthConnectSetMetric,
            sessionId: Long,
            sessionStartedAt: Long,
            sessionEndedAt: Long,
        ): Set<Long> = error("the set figures' write is not granted here")

        override suspend fun deleteSetFigures(
            metric: HealthConnectSetMetric,
            sessionId: Long,
            sessionStartedAt: Long,
            setIds: Set<Long>,
        ) = error("the set figures' write is not granted here")

        override suspend fun writeBodyReadings(writes: List<HealthConnectBodyWrite>) {
            failure?.let { throw it }
            writes.forEach { weights += "${it.reading.metric}-${it.measurementId}-${it.reading.measuredAt}" }
        }

        override suspend fun deleteBodyReadings(removals: List<HealthConnectBodyRemoval>) =
            error("every seeded entry holds its weight")

        override suspend fun readCalories(
            from: Long,
            until: Long,
        ): List<HealthConnectCaloriesRecord> = error("sharing never reads")

        override suspend fun readHeartRate(
            from: Long,
            until: Long,
        ): HealthConnectHeartRate? = error("sharing never reads")

        override suspend fun readSessions(
            startedFrom: Long,
            startedUntil: Long,
        ): List<HealthConnectRecord> = error("sharing never reads")

        override suspend fun readBodyReadings(
            metric: HealthConnectBodyMetric,
            measuredFrom: Long,
            measuredUntil: Long,
        ): List<HealthConnectBodyRecord> = error("sharing never reads")

        override val canRevokeAccess: Boolean = true

        override suspend fun revokeAccess() = Unit
    }

    private companion object {
        val RUN: UUID = UUID.fromString("6f1c2a52-6d0e-4b7e-9d3a-2b1f0c9a8e77")
        const val NOW = 400L * 86_400_000L
        const val DAY = 86_400_000L
        const val HOUR = 3_600_000L
    }
}

private object NoBackfillSetsConsent : HealthConnectSetsConsent {

    override suspend fun isGiven(): Boolean = false

    override suspend fun set(given: Boolean) = Unit
}
