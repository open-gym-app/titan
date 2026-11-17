package com.titan.core.domain.usecase

import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class EvaluateUnlocksUseCaseTest {

    private val gamification = FakeGamificationRepository()
    private val sessions = FakeSessionRepository()
    private val unlocks = FakeUnlockRepository()
    private var spars = 0
    private val clock = MutableClock(now = NOW)

    private val evaluate = EvaluateUnlocksUseCase(gamification, sessions, { spars }, unlocks, clock)

    @Test
    fun `nothing earned stores nothing`() =
        runTest {
            assertEquals(emptySet<String>(), evaluate(at = 1))
            assertEquals(emptyMap<String, Long>(), unlocks.unlocked)
        }

    @Test
    fun `ten spars won unlock the dojo and the scarf, once`() =
        runTest {
            spars = 10

            assertEquals(setOf("dojo", "scarf"), evaluate(at = 1))
            assertEquals(emptySet<String>(), evaluate(at = 2))
            assertEquals(mapOf("dojo" to 1L, "scarf" to 1L), unlocks.unlocked)
        }

    @Test
    fun `an unlock survives its condition lapsing`() =
        runTest {
            spars = 10
            evaluate(at = 1)

            spars = 0
            evaluate(at = 2)

            assertEquals(setOf("dojo", "scarf"), unlocks.unlocked.keys)
        }

    @Test
    fun `distance is every distance set's, across sessions`() =
        runTest {
            ranOnce(km = 60)
            ranOnce(km = 40)

            assertEquals(setOf("trail", "cap"), evaluate(at = 1))
        }

    @Test
    fun `just under the distance unlocks nothing`() =
        runTest {
            ranOnce(km = 99)

            assertEquals(emptySet<String>(), evaluate(at = 1))
        }

    @Test
    fun `distance is judged as of the moment, not counting a run finished after it`() =
        runTest {
            ranOnce(km = 60, finishedAt = 10)
            ranOnce(km = 40, finishedAt = 30)

            assertEquals(emptySet<String>(), evaluate(at = 20))
            assertEquals(setOf("trail", "cap"), evaluate(at = 30))
            assertEquals(mapOf("trail" to 30L, "cap" to 30L), unlocks.unlocked)
        }

    @Test
    fun `a distance the caller already holds is used instead of the store's`() =
        runTest {
            assertEquals(setOf("trail", "cap"), evaluate(at = 5, distanceByThen = 10_000_000))
            assertEquals(mapOf("trail" to 5L, "cap" to 5L), unlocks.unlocked)
        }

    @Test
    fun `with a later session on file, the running figures' unlocks are stamped now and distance's then`() =
        runTest {
            spars = 10
            ranOnce(km = 100, finishedAt = 10)
            ranOnce(km = 0, finishedAt = 50)

            assertEquals(setOf("dojo", "scarf", "trail", "cap"), evaluate(at = 10))
            assertEquals(
                mapOf("trail" to 10L, "cap" to 10L, "dojo" to NOW, "scarf" to NOW),
                unlocks.unlocked,
            )
        }

    @Test
    fun `with nothing given, the moment judged is now`() =
        runTest {
            spars = 10

            assertEquals(setOf("dojo", "scarf"), evaluate())
            assertEquals(mapOf("dojo" to NOW, "scarf" to NOW), unlocks.unlocked)
        }

    private suspend fun ranOnce(
        km: Long,
        finishedAt: Long = 1,
    ) {
        val id = sessions.insert(
            WorkoutSession(
                completedAt = finishedAt,
                isInProgress = false,
                lastActiveAt = finishedAt,
                createdAt = 0,
                updatedAt = finishedAt,
            ),
        )
        val slot = sessions.addExercise(sessionId = id)
        sessions.insertSet(
            WorkoutSet(
                sessionExerciseId = slot,
                setNumber = 1,
                distance = km * 100_000,
                duration = 600,
                isCompleted = true,
                completedAt = 1,
                createdAt = 1,
                updatedAt = 1,
            ),
        )
    }

    private companion object {
        const val NOW = 1_000_000L
    }
}
