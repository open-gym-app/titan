package com.titan.core.domain.usecase

import com.titan.core.domain.model.FeedEffect
import com.titan.core.domain.model.FeedResult
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanCheckpoint
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.TitanLifeRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedUseCaseTest {

    private val titan = OneTitan(fuel = 22)
    private val pantry = FakePantry(mutableMapOf("steak" to mutableListOf(11L, 12L)))
    private val feed = FeedUseCase(pantry, titan)

    @Test
    fun `feeding eats the oldest copy, at the moment the fuel was read`() =
        runTest {
            val result = feed(PET, "steak")

            assertEquals(FeedResult.Fed(FeedEffect(before = 22, after = 62)), result)
            assertEquals(listOf(Triple(11L, PET, NOW)), pantry.eaten)
        }

    @Test
    fun `a meal that would overfill the tank reports only what fits`() =
        runTest {
            titan.fuel = 80

            assertEquals(FeedResult.Fed(FeedEffect(before = 80, after = 100)), feed(PET, "steak"))
            assertEquals(20, FeedEffect(before = 80, after = 100).change)
        }

    @Test
    fun `a full titan is not fed, and nothing is eaten`() =
        runTest {
            titan.fuel = 100

            assertEquals(FeedResult.Full, feed(PET, "steak"))
            assertTrue(pantry.eaten.isEmpty())
        }

    @Test
    fun `none in stock is out of stock`() =
        runTest {
            assertEquals(FeedResult.OutOfStock, feed(PET, "rice"))
        }

    @Test
    fun `a trophy or an unknown id is not food`() =
        runTest {
            assertEquals(FeedResult.NotFood, feed(PET, "iron_crown"))
            assertEquals(FeedResult.NotFood, feed(PET, "ambrosia"))
        }

    @Test
    fun `a pet that is not there is not found, and nothing is eaten`() =
        runTest {
            assertEquals(FeedResult.NotFound, feed(PET + 1, "steak"))
            assertTrue(pantry.eaten.isEmpty())
        }

    @Test
    fun `a pet that is not there is not found even with none in stock`() =
        runTest {
            assertEquals(FeedResult.NotFound, feed(PET + 1, "rice"))
        }

    @Test
    fun `none in stock is out of stock even for a full titan`() =
        runTest {
            titan.fuel = 100

            assertEquals(FeedResult.OutOfStock, feed(PET, "rice"))
        }

    @Test
    fun `the last copy feeds once`() =
        runTest {
            pantry.stock["shake"] = mutableListOf(20L)

            assertTrue(feed(PET, "shake") is FeedResult.Fed)
            assertEquals(FeedResult.OutOfStock, feed(PET, "shake"))
        }

    private class FakePantry(val stock: MutableMap<String, MutableList<Long>>) : PantryRepository {

        val eaten = mutableListOf<Triple<Long, Long, Long>>()

        override fun observePantry(): Flow<List<PantryEntry>> = flowOf(emptyList())

        override suspend fun oldestInStock(foodId: String): Long? =
            stock[foodId]?.firstOrNull { item -> eaten.none { it.first == item } }

        override suspend fun consume(
            collectedItemId: Long,
            petId: Long,
            fedAt: Long,
        ) {
            check(eaten.none { it.first == collectedItemId })
            eaten += Triple(collectedItemId, petId, fedAt)
        }

        override suspend fun markSeen(foodId: String) = Unit

        override suspend fun <T> atomically(block: suspend () -> T): T = block()
    }

    private class OneTitan(var fuel: Int) : TitanLifeRepository {

        override fun observe(petId: Long): Flow<TitanLife?> = flowOf(life())

        override suspend fun <R> update(
            petId: Long,
            block: suspend (life: TitanLife, now: Long) -> R,
        ): R? = if (petId == PET) block(life(), NOW) else null

        override suspend fun activate(petId: Long): Boolean = petId == PET

        private fun life() = TitanLife(fuel, TitanActivity.IDLE, NOW, emptyList(), TitanCheckpoint(fuel, NOW))
    }

    private companion object {
        const val PET = 3L
        const val NOW = 1_788_603_600_000L
    }
}
