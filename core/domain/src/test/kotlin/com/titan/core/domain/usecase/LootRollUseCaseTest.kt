package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeCollectedItemRepository
import com.titan.core.domain.fake.FakeGamificationRepository
import com.titan.core.domain.fake.FakePetRepository
import com.titan.core.domain.fake.FakeSessionRepository
import com.titan.core.domain.gamification.DropRates
import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.random.RandomSource
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/** The step between a decision and a row: what a finished session's roll means, and the once. */
class LootRollUseCaseTest {

    private val gamification = FakeGamificationRepository()
    private val inventory = FakeCollectedItemRepository()

    /** Rolls the lowest number there is, which lands in the first band and takes its first entry. */
    private fun rolling(vararg numbers: Int) =
        LootRollUseCase(
            dropTable = DropTableEvaluator(SequencedRandomSource(numbers.toList()), listOf(ONLY_COLLECTIBLE)),
            collectedItemRepository = inventory,
            gamificationRepository = gamification,
            petRepository = FakePetRepository(),
            sessionRepository = FakeSessionRepository(),
        )

    private val rollLoot = rolling(0, 0)

    @Test
    fun `a finished session's drop is written under the session-finished trigger`() =
        runTest {
            val dropped = rollLoot(SESSION_ID, FINISHED_AT)

            assertEquals(ONLY_COLLECTIBLE, dropped)
            assertEquals(
                listOf(CollectedItem(1L, ONLY_COLLECTIBLE.id, DropSource.SESSION_FINISHED.key, FINISHED_AT)),
                inventory.recorded,
            )
        }

    @Test
    fun `the drop is dated to the workout, not to the roll`() =
        runTest {
            rollLoot(SESSION_ID, FINISHED_AT)

            assertEquals(FINISHED_AT, inventory.recorded.single().acquiredAt)
        }

    @Test
    fun `a table that pays out nothing writes no row`() =
        runTest {
            val dropped = rolling(DropRates.TOTAL_WEIGHT - 1)(SESSION_ID, FINISHED_AT)

            assertNull(dropped)
            assertTrue(inventory.recorded.isEmpty())
        }

    @Test
    fun `rolling the same session again drops nothing and writes nothing`() =
        runTest {
            val rollTwice = rolling(0, 0, 0, 0)
            val first = rollTwice(SESSION_ID, FINISHED_AT)

            val second = rollTwice(SESSION_ID, FINISHED_AT)

            assertEquals(ONLY_COLLECTIBLE, first)
            assertNull(second)
            assertEquals(1, inventory.recorded.size)
        }

    @Test
    fun `another session is rolled for on its own claim`() =
        runTest {
            val rollTwice = rolling(0, 0, 0, 0)
            rollTwice(SESSION_ID, FINISHED_AT)

            val other = rollTwice(SESSION_ID + 1, FINISHED_AT)

            assertEquals(ONLY_COLLECTIBLE, other)
            assertEquals(2, inventory.recorded.size)
        }

    @Test
    fun `a claim spent on a roll that paid nothing is not returned`() =
        runTest {
            val rollTwice = rolling(DropRates.TOTAL_WEIGHT - 1, 0, 0)
            rollTwice(SESSION_ID, FINISHED_AT)

            val second = rollTwice(SESSION_ID, FINISHED_AT)

            assertNull(second)
            assertTrue(inventory.recorded.isEmpty())
        }

    @Test
    fun `a store that refuses the drop throws, and the claim stays spent`() =
        runTest {
            val rollTwice = rolling(0, 0, 0, 0)
            inventory.failNext = IllegalStateException("the inventory is not writable")

            val thrown = runCatching { rollTwice(SESSION_ID, FINISHED_AT) }.exceptionOrNull()
            val afterwards = rollTwice(SESSION_ID, FINISHED_AT)

            assertTrue("expected the store's refusal to propagate, got $thrown", thrown is IllegalStateException)
            assertNull(afterwards)
            assertTrue(inventory.recorded.isEmpty())
        }

    private companion object {

        const val SESSION_ID = 7L

        val FINISHED_AT: Instant = Instant.parse("2026-03-02T18:00:00Z")

        /** The whole catalogue these tests roll against. */
        val ONLY_COLLECTIBLE = Collectible(
            id = "test_chalk",
            rarity = Rarity.COMMON,
            source = DropSource.SESSION_FINISHED,
        )
    }
}

/** Hands the evaluator exactly the numbers a test wrote down, and refuses to invent more. */
private class SequencedRandomSource(private val numbers: List<Int>) : RandomSource {

    private var drawn = 0

    override fun nextInt(bound: Int): Int {
        check(drawn < numbers.size) { "asked for ${drawn + 1} numbers, given ${numbers.size}" }
        return numbers[drawn++]
    }
}
