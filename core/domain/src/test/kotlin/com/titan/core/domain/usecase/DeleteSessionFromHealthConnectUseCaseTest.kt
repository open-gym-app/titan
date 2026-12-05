package com.titan.core.domain.usecase

import com.titan.core.domain.healthconnect.HealthConnectAccess
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.HealthConnectError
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
            delete(sessionId = 7L, startedAt = 1_000L).getOrThrow()

            assertEquals(listOf("delete-calories 7", "delete-session 7"), healthConnect.calls)
            assertEquals(listOf(7L to 1_000L), healthConnect.caloriesDeletes)
            assertEquals(listOf(7L to 1_000L), healthConnect.sessionDeletes)
        }

    @Test
    fun `without the calories permission the session alone is deleted`() =
        runTest {
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_EXERCISE)

            delete(sessionId = 7L, startedAt = 1_000L).getOrThrow()

            assertEquals(listOf("delete-session 7"), healthConnect.calls)
        }

    @Test
    fun `without the exercise permission the calories still go, and the session is refused`() =
        runTest {
            // A figure left behind without its workout is the one thing the sync never writes.
            healthConnect.granted = setOf(HealthConnectAccess.WRITE_TOTAL_CALORIES_BURNED)

            val failure = delete(sessionId = 7L, startedAt = 1_000L).exceptionOrNull()

            assertEquals(HealthConnectError.NotPermitted(HealthConnectAccess.WRITE_EXERCISE), failure)
            assertEquals(listOf("delete-calories 7"), healthConnect.calls)
        }

    @Test
    fun `with nothing granted nothing is deleted`() =
        runTest {
            healthConnect.granted = emptySet()

            val failure = delete(sessionId = 7L, startedAt = 1_000L).exceptionOrNull()

            assertTrue(failure is HealthConnectError.NotPermitted)
            assertTrue(healthConnect.calls.isEmpty())
        }

    @Test
    fun `a Health Connect that is not installed is refused without asking it anything`() =
        runTest {
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED

            val failure = delete(sessionId = 7L, startedAt = 1_000L).exceptionOrNull()

            assertEquals(HealthConnectError.Unavailable(HealthConnectAvailability.NOT_INSTALLED), failure)
            assertTrue(healthConnect.calls.isEmpty())
        }

    @Test
    fun `a provider that throws comes back in the result`() =
        runTest {
            val thrown = IllegalStateException("the provider went away")
            healthConnect.failure = thrown

            assertEquals(thrown, delete(sessionId = 7L, startedAt = 1_000L).exceptionOrNull())
        }

    @Test
    fun `a cancellation is rethrown rather than reported`() =
        runTest {
            healthConnect.failure = CancellationException("the job was stopped")

            val thrown = runCatching { delete(sessionId = 7L, startedAt = 1_000L) }.exceptionOrNull()

            assertTrue("expected the cancellation to propagate, got $thrown", thrown is CancellationException)
        }
}
