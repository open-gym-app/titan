package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillPhase
import com.titan.core.domain.healthconnect.HealthConnectBackfillPosition
import com.titan.core.domain.healthconnect.HealthConnectBackfillRequest
import com.titan.core.domain.healthconnect.HealthConnectBackfillStep
import com.titan.core.domain.healthconnect.HealthConnectBodyMetric
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FakeBodyMeasurementRepository
import com.titan.core.domain.repository.FinishedSessionActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class BackfillHealthConnectUseCaseTest {

    private val healthConnect = FakeHealthConnect()
    private val sessions = FakeHealthConnectSessionRepository()
    private val measurements = FakeBodyMeasurementRepository()
    private val clock = MutableClock(now = NOW)
    private val backfill = BackfillHealthConnectUseCase(
        healthConnect = healthConnect,
        sessions = sessions,
        measurements = measurements,
        syncSession = SyncToHealthConnectUseCase(
            healthConnect,
            sessions,
            FakeHealthConnectVersions(),
            FakeSetsConsent(),
            clock,
        ),
        syncBody = SyncBodyToHealthConnectUseCase(healthConnect, measurements, FakeHealthConnectVersions()),
        batchSize = 2,
    )

    private val everything = HealthConnectBackfillRequest(startedFrom = 0L, includeFileImports = false)

    private fun session(
        id: Long,
        createdAt: Long,
        importedFromFile: Boolean = false,
        healthConnectId: String? = null,
        isInProgress: Boolean = false,
    ) {
        sessions.sessions += FinishedSessionActivity(
            session = WorkoutSession(
                id = id,
                createdAt = createdAt,
                completedAt = if (isInProgress) null else createdAt + HOUR,
                isInProgress = isInProgress,
                lastActiveAt = createdAt + HOUR,
                updatedAt = createdAt + HOUR,
                healthConnectId = healthConnectId,
                healthConnectActivity = healthConnectId?.let { WorkoutActivity.RUNNING },
                importedFromFile = importedFromFile,
            ),
            exercises = listOf(ExerciseActivity(Discipline.STRENGTH, activity = null)),
        )
    }

    private suspend fun measurement(
        createdAt: Long,
        weight: Long? = 80_000_000L,
        bodyFat: Int? = null,
        waist: Int? = null,
        fromHealthConnect: Boolean = false,
    ): Long =
        measurements.insert(
            BodyMeasurement(
                weight = weight,
                bodyFat = bodyFat,
                waist = waist,
                createdAt = createdAt,
                updatedAt = createdAt,
                fromHealthConnect = fromHealthConnect,
            ),
        )

    /** Steps [request] from [begin] to the end, as the worker does, and answers the last step. */
    private suspend fun runToEnd(request: HealthConnectBackfillRequest = everything): HealthConnectBackfillStep {
        var position = backfill.begin(request).getOrThrow()
        while (true) {
            val step = backfill.step(request, position)
            if (step !is HealthConnectBackfillStep.Advanced) return step
            position = step.position
        }
    }

    // ------------------------------------------------------------------ counting

    @Test
    fun `the count splits logged workouts from file imports, and leaves out Health Connect's own`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 20 * DAY, importedFromFile = true)
            session(id = 3, createdAt = 30 * DAY, healthConnectId = "watch-run")
            session(id = 4, createdAt = 40 * DAY, isInProgress = true)
            measurement(createdAt = 15 * DAY)
            measurement(createdAt = 16 * DAY, weight = null, waist = 820)
            measurement(createdAt = 17 * DAY, fromHealthConnect = true)

            assertEquals(
                HealthConnectBackfillCount(
                    workouts = 1,
                    workoutsFromFiles = 1,
                    measurements = 1,
                    measurementsWithWeight = 1,
                    measurementsWithBodyFat = 0,
                ),
                backfill.count(0L),
            )
            assertEquals(
                HealthConnectBackfillCount(workouts = 0, workoutsFromFiles = 1, measurements = 0),
                backfill.count(18 * DAY),
            )
        }

    // ------------------------------------------------------------------ beginning

    @Test
    fun `a run begins with the workouts and counts what may be written`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 20 * DAY, importedFromFile = true)
            measurement(createdAt = 15 * DAY)

            assertEquals(
                HealthConnectBackfillPosition(phase = HealthConnectBackfillPhase.WORKOUTS, total = 2),
                backfill.begin(everything).getOrThrow(),
            )
            assertEquals(3, backfill.begin(everything.copy(includeFileImports = true)).getOrThrow().total)
        }

    @Test
    fun `without the exercise write a run begins with the weigh-ins, and without the body writes counts none`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            measurement(createdAt = 15 * DAY)
            measurement(createdAt = 16 * DAY, weight = null, bodyFat = 150)

            healthConnect.granted = setOf(HealthConnectAccess.WRITE_BODY_FAT)
            assertEquals(
                HealthConnectBackfillPosition(phase = HealthConnectBackfillPhase.MEASUREMENTS, total = 1),
                backfill.begin(everything).getOrThrow(),
            )

            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
            assertEquals(
                HealthConnectBackfillPosition(phase = HealthConnectBackfillPhase.WORKOUTS, total = 1),
                backfill.begin(everything).getOrThrow(),
            )
        }

    /**
     * Each body figure's write is granted on its own: with only the weight's, an entry holding
     * only a body fat has nothing to send, so it is neither counted nor visited.
     */
    @Test
    fun `with one body figure granted, only the entries holding it are counted and sent`() =
        runTest {
            val weight = measurement(createdAt = 15 * DAY)
            measurement(createdAt = 16 * DAY, weight = null, bodyFat = 150)
            val both = measurement(createdAt = 17 * DAY, bodyFat = 140)
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_WEIGHT)

            val count = backfill.count(0L)
            assertEquals(3, count.measurements)
            assertEquals(2, count.measurementsWritable(listOf(HealthConnectBodyMetric.WEIGHT)))
            assertEquals(2, count.measurementsWritable(listOf(HealthConnectBodyMetric.BODY_FAT)))
            assertEquals(3, count.measurementsWritable(HealthConnectBodyMetric.entries))
            assertEquals(0, count.measurementsWritable(emptyList()))

            val end = runToEnd()

            assertEquals(2, end.position.total)
            assertEquals(2, end.position.done)
            assertEquals(listOf(both, weight), healthConnect.bodyWrites.map { it.measurementId })
            assertTrue(healthConnect.bodyWrites.all { it.reading.metric == HealthConnectBodyMetric.WEIGHT })
            assertTrue(healthConnect.bodyDeletes.isEmpty())
        }

    @Test
    fun `a run with nothing writable, or no Health Connect, is refused`() =
        runTest {
            healthConnect.granted = setOf(HealthConnectAccess.READ_EXERCISE)
            assertEquals(
                HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE),
                backfill.begin(everything).exceptionOrNull(),
            )

            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
            assertEquals(
                HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED),
                backfill.begin(everything).exceptionOrNull(),
            )
        }

    @Test
    fun `a cancelled begin is rethrown, not returned`() {
        val cancelling = BackfillHealthConnectUseCase(
            healthConnect = object : com.titan.core.domain.healthconnect.HealthConnect by healthConnect {
                override suspend fun grantedAccess(): Set<HealthConnectAccess> = throw CancellationException("gone")
            },
            sessions = sessions,
            measurements = measurements,
            syncSession = SyncToHealthConnectUseCase(
                healthConnect,
                sessions,
                FakeHealthConnectVersions(),
                FakeSetsConsent(),
                clock,
            ),
            syncBody = SyncBodyToHealthConnectUseCase(healthConnect, measurements, FakeHealthConnectVersions()),
        )

        assertThrows(
            CancellationException::class.java,
        ) { kotlinx.coroutines.runBlocking { cancelling.begin(everything) } }
    }

    @Test
    fun `a batch must hold a row`() {
        assertThrows(IllegalArgumentException::class.java) {
            BackfillHealthConnectUseCase(
                healthConnect,
                sessions,
                measurements,
                SyncToHealthConnectUseCase(
                    healthConnect,
                    sessions,
                    FakeHealthConnectVersions(),
                    FakeSetsConsent(),
                    clock,
                ),
                SyncBodyToHealthConnectUseCase(healthConnect, measurements, FakeHealthConnectVersions()),
                batchSize = 0,
            )
        }
    }

    // ------------------------------------------------------------------ writing

    @Test
    fun `workouts go newest first, a batch at a time, then the weigh-ins, and the run finishes`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 30 * DAY)
            session(id = 3, createdAt = 20 * DAY)
            val older = measurement(createdAt = 5 * DAY)
            val newer = measurement(createdAt = 25 * DAY)

            val end = runToEnd()

            assertTrue(end is HealthConnectBackfillStep.Finished)
            assertEquals(HealthConnectBackfillPhase.DONE, end.position.phase)
            assertEquals(5, end.position.done)
            assertEquals(5, end.position.total)
            assertEquals(listOf(2L, 3L, 1L), healthConnect.written.map { it.sessionId })
            assertEquals(
                listOf(newer, older),
                healthConnect.bodyWrites.filter { it.reading.metric == HealthConnectBodyMetric.WEIGHT }
                    .map { it.measurementId },
            )
            // Two full batches of two, then the short one that ends each pass.
            assertEquals(listOf(2, 2), sessions.shareReads)
        }

    @Test
    fun `sessions sharing a start are each written once, by id`() =
        runTest {
            (1L..5L).forEach { session(id = it, createdAt = 10 * DAY) }

            runToEnd()

            assertEquals(listOf(5L, 4L, 3L, 2L, 1L), healthConnect.written.map { it.sessionId })
        }

    @Test
    fun `a range leaves out what is older, and file imports go only when asked for`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 30 * DAY)
            session(id = 3, createdAt = 40 * DAY, importedFromFile = true)
            session(id = 4, createdAt = 50 * DAY, healthConnectId = "watch-run")

            runToEnd(HealthConnectBackfillRequest(startedFrom = 20 * DAY, includeFileImports = false))
            assertEquals(listOf(2L), healthConnect.written.map { it.sessionId })

            healthConnect.written.clear()
            runToEnd(HealthConnectBackfillRequest(startedFrom = 20 * DAY, includeFileImports = true))
            assertEquals(listOf(3L, 2L), healthConnect.written.map { it.sessionId })
        }

    @Test
    fun `a second run writes the same records again under the same keys, and nothing else`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 20 * DAY)
            measurement(createdAt = 15 * DAY)

            runToEnd()
            val first = healthConnect.written.map { it.sessionId to it.session.startedAt }
            val firstBody = healthConnect.bodyWrites.map { it.measurementId to it.reading.measuredAt }
            healthConnect.written.clear()
            healthConnect.bodyWrites.clear()
            runToEnd()

            // The client record id is built from exactly these pairs (see HealthConnectRecords), so
            // the provider replaces each record rather than adding one.
            assertEquals(first, healthConnect.written.map { it.sessionId to it.session.startedAt })
            assertEquals(firstBody, healthConnect.bodyWrites.map { it.measurementId to it.reading.measuredAt })
        }

    @Test
    fun `a write that fails stops just after the last row written, and the run resumes from there`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 20 * DAY)
            session(id = 3, createdAt = 30 * DAY)
            val limit = IOException("rate limited")
            healthConnect.afterWrite = { if (healthConnect.written.size == 2) healthConnect.failure = limit }

            val begun = backfill.begin(everything).getOrThrow()
            val stopped = backfill.step(everything, begun)

            assertTrue(stopped is HealthConnectBackfillStep.Stopped)
            stopped as HealthConnectBackfillStep.Stopped
            assertEquals(limit, stopped.failure)
            assertEquals(1, stopped.position.done)
            assertEquals(30 * DAY to 3L, stopped.position.beforeAt to stopped.position.beforeId)

            healthConnect.failure = null
            healthConnect.afterWrite = {}
            healthConnect.written.clear()
            var position = stopped.position
            while (true) {
                val step = backfill.step(everything, position)
                position = step.position
                if (step is HealthConnectBackfillStep.Finished) break
            }
            assertEquals(listOf(2L, 1L), healthConnect.written.map { it.sessionId })
            assertEquals(3, position.done)
        }

    @Test
    fun `a session Health Connect refuses as a record is skipped, and the older ones still go`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 20 * DAY)
            session(id = 3, createdAt = 30 * DAY)
            healthConnect.rejected = setOf(2L)

            val end = runToEnd()

            assertTrue(end is HealthConnectBackfillStep.Finished)
            assertEquals(listOf(3L, 1L), healthConnect.written.map { it.sessionId })
            assertEquals(3, end.position.done)
            assertEquals(2, end.position.shared)
        }

    @Test
    fun `an entry Health Connect refuses as a record is skipped, and the rest of its batch still goes`() =
        runTest {
            val older = measurement(createdAt = 5 * DAY)
            val refused = measurement(createdAt = 6 * DAY)
            val newer = measurement(createdAt = 7 * DAY)
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_WEIGHT)
            healthConnect.rejected = setOf(refused)

            val end = runToEnd()

            assertTrue(end is HealthConnectBackfillStep.Finished)
            assertEquals(listOf(newer, older), healthConnect.bodyWrites.map { it.measurementId })
            assertEquals(3, end.position.done)
            assertEquals(2, end.position.shared)
        }

    @Test
    fun `a session deleted after its page was read is dealt with but not counted as shared`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            session(id = 2, createdAt = 20 * DAY)
            // Both on the one page; the older is deleted once the newer has been written.
            healthConnect.afterWrite = { sessions.sessions.removeAll { it.session.id == 1L } }

            val end = runToEnd()

            assertEquals(listOf(2L), healthConnect.written.map { it.sessionId })
            assertEquals(2, end.position.done)
            assertEquals(1, end.position.shared)
        }

    @Test
    fun `a weigh-in that fails stops the run where it was`() =
        runTest {
            measurement(createdAt = 5 * DAY)
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_WEIGHT)
            healthConnect.failure = IOException("provider gone")

            val begun = backfill.begin(everything).getOrThrow()
            val step = backfill.step(everything, begun)

            assertTrue(step is HealthConnectBackfillStep.Stopped)
            assertEquals(begun, step.position)
        }

    @Test
    fun `a cancellation mid-batch is rethrown`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            val begun = backfill.begin(everything).getOrThrow()
            healthConnect.failure = CancellationException("stopped")

            var thrown: Throwable? = null
            try {
                backfill.step(everything, begun)
            } catch (cancellation: CancellationException) {
                thrown = cancellation
            }
            assertTrue(thrown is CancellationException)
        }

    @Test
    fun `access taken back mid-run stops the workouts, and ends the weigh-ins`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            measurement(createdAt = 5 * DAY)
            val begun = backfill.begin(everything).getOrThrow()

            healthConnect.granted = setOf(HealthConnectAccess.WRITE_WEIGHT)
            val workouts = backfill.step(everything, begun)
            assertEquals(
                HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE),
                (workouts as HealthConnectBackfillStep.Stopped).failure,
            )

            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)
            val atWeighIns = begun.copy(phase = HealthConnectBackfillPhase.MEASUREMENTS)
            val weighIns = backfill.step(everything, atWeighIns)
            assertTrue(weighIns is HealthConnectBackfillStep.Finished)
            assertTrue(healthConnect.bodyWrites.isEmpty())
        }

    @Test
    fun `a Health Connect gone mid-run, or a grant that cannot be read, stops the run where it was`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            val begun = backfill.begin(everything).getOrThrow()

            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
            val gone = backfill.step(everything, begun) as HealthConnectBackfillStep.Stopped
            assertEquals(HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED), gone.failure)
            assertEquals(begun, gone.position)

            healthConnect.availability = HealthConnectAvailability.AVAILABLE
            val unreadable = BackfillHealthConnectUseCase(
                healthConnect = object : com.titan.core.domain.healthconnect.HealthConnect by healthConnect {
                    override suspend fun grantedAccess(): Set<HealthConnectAccess> = throw IOException("no answer")
                },
                sessions = sessions,
                measurements = measurements,
                syncSession = SyncToHealthConnectUseCase(
                    healthConnect,
                    sessions,
                    FakeHealthConnectVersions(),
                    FakeSetsConsent(),
                    clock,
                ),
                syncBody = SyncBodyToHealthConnectUseCase(healthConnect, measurements, FakeHealthConnectVersions()),
            )
            val failed = unreadable.step(everything, begun) as HealthConnectBackfillStep.Stopped
            assertTrue(failed.failure is IOException)
            assertFalse(healthConnect.written.isNotEmpty())
        }

    @Test
    fun `a page that cannot be read stops the run where it was, rather than throwing`() =
        runTest {
            session(id = 1, createdAt = 10 * DAY)
            val begun = backfill.begin(everything).getOrThrow()
            val unreadable = BackfillHealthConnectUseCase(
                healthConnect = healthConnect,
                sessions = object : com.titan.core.domain.repository.HealthConnectSessionRepository by sessions {
                    override suspend fun getToShare(
                        startedFrom: Long,
                        includeFromFiles: Boolean,
                        beforeStartedAt: Long,
                        beforeId: Long,
                        limit: Int,
                    ): List<WorkoutSession> = throw IllegalStateException("database closed")
                },
                measurements = measurements,
                syncSession = SyncToHealthConnectUseCase(
                    healthConnect,
                    sessions,
                    FakeHealthConnectVersions(),
                    FakeSetsConsent(),
                    clock,
                ),
                syncBody = SyncBodyToHealthConnectUseCase(healthConnect, measurements, FakeHealthConnectVersions()),
            )

            val stopped = unreadable.step(everything, begun) as HealthConnectBackfillStep.Stopped

            assertTrue(stopped.failure is IllegalStateException)
            assertEquals(begun, stopped.position)
            assertTrue(healthConnect.written.isEmpty())
        }

    @Test
    fun `a run already done stays done`() =
        runTest {
            val done = HealthConnectBackfillPosition(phase = HealthConnectBackfillPhase.DONE, done = 3, total = 3)

            assertEquals(HealthConnectBackfillStep.Finished(done), backfill.step(everything, done))
        }

    private companion object {
        const val NOW = 400L * 86_400_000L
        const val DAY = 86_400_000L
        const val HOUR = 3_600_000L
    }
}
