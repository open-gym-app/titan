package com.titan.core.domain.usecase

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class ReleasePetUseCaseTest {

    private val pets = FakePetRepository()
    private val release = ReleasePetUseCase(pets, clock = { NOW })

    @Test
    fun `releasing the only titan leaves none`() =
        runTest {
            val brick = hatch(egg = 1)

            assertTrue(release(brick))

            assertNull(pets.observeActive().first())
            assertEquals(0, pets.count())
        }

    @Test
    fun `keeping the newcomer releases the titan before it and makes it active`() =
        runTest {
            val old = hatch(egg = 1)
            val newcomer = hatch(egg = 2)

            assertTrue(release.keep(keep = newcomer, release = old))

            assertEquals(listOf(newcomer), pets.observeAll().first().map { it.id })
            assertEquals(newcomer, pets.observeActive().first()?.id)
        }

    @Test
    fun `keeping the current titan releases the newcomer and changes nothing else`() =
        runTest {
            val current = hatch(egg = 1)
            val newcomer = hatch(egg = 2)

            assertTrue(release.keep(keep = current, release = newcomer))

            assertEquals(current, pets.observeActive().first()?.id)
            // The egg answers for the pet it hatched, released or not: it does not hatch twice.
            assertEquals(newcomer, pets.findByEgg(2)?.id)
        }

    @Test
    fun `a choice between a titan and itself, or one already gone, changes nothing`() =
        runTest {
            val current = hatch(egg = 1)
            val newcomer = hatch(egg = 2)
            release(newcomer)

            assertFalse(release.keep(keep = current, release = current))
            assertFalse(release.keep(keep = current, release = newcomer))
            assertEquals(current, pets.observeActive().first()?.id)
        }

    @Test
    fun `a second answer to a choice already made releases nothing`() =
        runTest {
            val old = hatch(egg = 1)
            val newcomer = hatch(egg = 2)
            release.keep(keep = newcomer, release = old)

            assertFalse(release.keep(keep = old, release = newcomer))

            assertEquals(listOf(newcomer), pets.observeAll().first().map { it.id })
            assertEquals(newcomer, pets.observeActive().first()?.id)
        }

    private suspend fun hatch(egg: Long): Long =
        pets.hatch(collectedItemId = egg, speciesId = "iron_cub", hatchedAt = Instant.EPOCH).pet.id

    private companion object {
        const val NOW = 1_788_603_600_000L
    }
}
