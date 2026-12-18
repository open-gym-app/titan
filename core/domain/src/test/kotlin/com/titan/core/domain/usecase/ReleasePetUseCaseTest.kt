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
    fun `releasing one titan of several keeps the others, and the active one stays`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            val third = hatch(egg = 3)

            assertTrue(release(second))

            assertEquals(listOf(first, third), pets.observeAll().first().map { it.id })
            assertEquals(first, pets.observeActive().first()?.id)
            // The egg answers for the pet it hatched, released or not: it does not hatch twice.
            assertEquals(second, pets.findByEgg(2)?.id)
        }

    @Test
    fun `releasing the active titan makes the oldest one left active`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            val third = hatch(egg = 3)

            assertTrue(release(first))

            assertEquals(second, pets.observeActive().first()?.id)
            assertEquals(listOf(second, third), pets.observeAll().first().map { it.id })
        }

    @Test
    fun `a titan released, or never there, is not released again`() =
        runTest {
            val first = hatch(egg = 1)
            val second = hatch(egg = 2)
            release(second)

            assertFalse(release(second))
            assertFalse(release(404))
            assertEquals(listOf(first), pets.observeAll().first().map { it.id })
        }

    private suspend fun hatch(egg: Long): Long =
        pets.hatch(collectedItemId = egg, speciesId = "iron_cub", hatchedAt = Instant.EPOCH).pet.id

    private companion object {
        const val NOW = 1_788_603_600_000L
    }
}
