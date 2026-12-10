package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
import com.titan.core.domain.healthconnect.HealthConnectSetFigure
import com.titan.core.domain.healthconnect.HealthConnectSetMetric
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DeleteSessionFromHealthConnectUseCaseTest {

    private val healthConnect = FakeHealthConnect()
    private val delete = DeleteSessionFromHealthConnectUseCase(healthConnect)

    @Test
    fun `the calories go first, then the session, both by the session's id and start`() =
        runTest {
            delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).getOrThrow()

            assertEquals(listOf("delete-calories 7", "delete-session 7"), healthConnect.calls)
            assertEquals(listOf(7L to 1_000L), healthConnect.caloriesDeletes)
            assertEquals(listOf(7L to 1_000L), healthConnect.sessionDeletes)
        }

    @Test
    fun `the sets' figures are read back over the session's span and deleted, before the calories`() =
        runTest {
            healthConnect.storeFigure(sessionId = 7L, setId = 70L, HealthConnectSetMetric.DISTANCE)
            healthConnect.storeFigure(sessionId = 7L, setId = 71L, HealthConnectSetMetric.DISTANCE)
            healthConnect.storeFigure(sessionId = 7L, setId = 70L, HealthConnectSetMetric.STEPS)
            // Another session's record over the same minutes is not this one's.
            healthConnect.storeFigure(sessionId = 8L, setId = 80L, HealthConnectSetMetric.DISTANCE)

            delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).getOrThrow()

            assertEquals(
                listOf(
                    "delete-set-figures DISTANCE 7",
                    "delete-set-figures STEPS 7",
                    "delete-calories 7",
                    "delete-session 7",
                ),
                healthConnect.calls,
            )
            assertEquals(
                HealthConnectSetMetric.entries.map { it to (1_000L until 3_601_000L) },
                healthConnect.setFigureReads,
            )
            assertEquals(listOf(8L), healthConnect.setFigures.map { it.sessionId })
        }

    @Test
    fun `a session that finished at its start reads its sets' figures back over the second it was written as`() =
        runTest {
            delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 900L).getOrThrow()

            assertEquals(1_000L until 2_000L, healthConnect.setFigureReads.first().second)
        }

    @Test
    fun `a set figure whose permission is refused is left, and the others still go`() =
        runTest {
            healthConnect.granted = HealthConnectAccess.entries.toSet() - HealthConnectAccess.WRITE_STEPS
            healthConnect.storeFigure(sessionId = 7L, setId = 70L, HealthConnectSetMetric.DISTANCE)
            healthConnect.storeFigure(sessionId = 7L, setId = 70L, HealthConnectSetMetric.STEPS)

            delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).getOrThrow()

            assertEquals(listOf(HealthConnectSetMetric.STEPS), healthConnect.setFigures.map { it.figure.metric })
        }

    @Test
    fun `without the exercise permission the sets' figures still go, and the session is refused`() =
        runTest {
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_DISTANCE)
            healthConnect.storeFigure(sessionId = 7L, setId = 70L, HealthConnectSetMetric.DISTANCE)

            val failure = delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).exceptionOrNull()

            assertEquals(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE), failure)
            assertEquals(listOf("delete-set-figures DISTANCE 7"), healthConnect.calls)
        }

    @Test
    fun `a provider that refuses to read the sets' figures back still has the calories and the session deleted`() =
        runTest {
            healthConnect.setFigureReadFailure = SecurityException("not allowed to read")
            healthConnect.storeFigure(sessionId = 7L, setId = 70L, HealthConnectSetMetric.DISTANCE)

            delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).getOrThrow()

            assertEquals(listOf("delete-calories 7", "delete-session 7"), healthConnect.calls)
        }

    @Test
    fun `a read back that fails otherwise is reported, so the delete is retried`() =
        runTest {
            val thrown = IllegalStateException("the provider went away")
            healthConnect.setFigureReadFailure = thrown

            val failure = delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).exceptionOrNull()

            assertEquals(thrown, failure)
            assertTrue(healthConnect.calls.isEmpty())
        }

    @Test
    fun `without the calories permission the session alone is deleted`() =
        runTest {
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)

            delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).getOrThrow()

            assertEquals(listOf("delete-session 7"), healthConnect.calls)
        }

    @Test
    fun `without the exercise permission the calories still go, and the session is refused`() =
        runTest {
            // A figure left behind without its workout is the one thing the sync never writes.
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED)

            val failure = delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).exceptionOrNull()

            assertEquals(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE), failure)
            assertEquals(listOf("delete-calories 7"), healthConnect.calls)
        }

    @Test
    fun `with nothing granted nothing is deleted`() =
        runTest {
            healthConnect.granted = emptySet()

            val failure = delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).exceptionOrNull()

            assertTrue(failure is HealthConnectError.NotPermitted)
            assertTrue(healthConnect.calls.isEmpty())
        }

    @Test
    fun `a Health Connect that is not installed is refused without asking it anything`() =
        runTest {
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED

            val failure = delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).exceptionOrNull()

            assertEquals(HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED), failure)
            assertTrue(healthConnect.calls.isEmpty())
        }

    @Test
    fun `a provider that throws comes back in the result`() =
        runTest {
            val thrown = IllegalStateException("the provider went away")
            healthConnect.failure = thrown

            assertEquals(thrown, delete(sessionId = 7L, startedAt = 1_000L, finishedAt = 3_601_000L).exceptionOrNull())
        }

    @Test
    fun `a cancellation is rethrown rather than reported`() =
        runTest {
            healthConnect.failure = CancellationException("the job was stopped")

            val thrown = runCatching {
                delete(
                    sessionId = 7L,
                    startedAt = 1_000L,
                    finishedAt = 3_601_000L,
                )
            }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }

    private fun FakeHealthConnect.storeFigure(
        sessionId: Long,
        setId: Long,
        metric: HealthConnectSetMetric,
    ) {
        setFigures += FakeHealthConnect.StoredSetFigure(
            sessionId = sessionId,
            sessionStartedAt = 1_000L,
            figure = HealthConnectSetFigure(setId, metric, startedAt = 61_000L, endedAt = 1_861_000L, value = 500_000L),
        )
    }
}
