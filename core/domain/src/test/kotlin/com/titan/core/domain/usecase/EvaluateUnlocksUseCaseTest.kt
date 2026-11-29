package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Unlocks
import com.titan.core.domain.random.RandomSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant

class EvaluateUnlocksUseCaseTest {

    private val pets = FakePetRepository()
    private val unlocks = FakeUnlockRepository()

    private val evaluate = EvaluateUnlocksUseCase(pets, unlocks, RandomSource { 0 })

    @Test
    fun `no titan, no drop`() =
        runTest {
            assertEquals(emptySet<String>(), evaluate(levelsGained = 3, at = 1))
            assertEquals(emptyMap<String, Long>(), unlocks.unlocked)
        }

    @Test
    fun `no level gained, no drop`() =
        runTest {
            hatch()

            assertEquals(emptySet<String>(), evaluate(levelsGained = 0, at = 1))
        }

    @Test
    fun `each level gained drops one item and stores it`() =
        runTest {
            hatch()

            assertEquals(setOf("rack"), evaluate(levelsGained = 1, at = 1))
            assertEquals(setOf("pool", "ring"), evaluate(levelsGained = 2, at = 2))
            assertEquals(mapOf("rack" to 1L, "pool" to 2L, "ring" to 2L), unlocks.unlocked)
        }

    @Test
    fun `an empty pool drops nothing more`() =
        runTest {
            hatch()
            evaluate(levelsGained = 50, at = 1)

            assertEquals(emptySet<String>(), evaluate(levelsGained = 1, at = 2))
            assertEquals(Unlocks.LEVEL_UP_POOL.size, unlocks.unlocked.size)
        }

    private suspend fun hatch() {
        pets.hatch(collectedItemId = 1, speciesId = "titan", hatchedAt = Instant.EPOCH)
    }
}
