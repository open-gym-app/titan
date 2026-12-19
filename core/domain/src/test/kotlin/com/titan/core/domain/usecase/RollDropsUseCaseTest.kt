package com.titan.core.domain.usecase

import com.titan.core.domain.fake.FakeGamificationRepository
import com.titan.core.domain.fake.FakeUnlockRepository
import com.titan.core.domain.fake.MutableClock
import com.titan.core.domain.gamification.Drops
import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.UnseenDrop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RollDropsUseCaseTest {

    private val gamification = FakeGamificationRepository()
    private val unlocks = FakeUnlockRepository()
    private val clock = MutableClock(now = NOW)

    private val rollDrops = RollDropsUseCase(gamification, unlocks, clock)

    @Test
    fun `at the first level with no achievement nothing is rolled`() =
        runTest {
            assertEquals(emptyList<String>(), rollDrops(at = 1))
            assertEquals(emptyMap<String, FakeUnlockRepository.Claim>(), unlocks.claimed)
        }

    @Test
    fun `every level-up and achievement reached is rolled once, in order`() =
        runTest {
            reachLevel(4)
            gamification.unlockAchievement("first_session", Instant.ofEpochMilli(3))

            rollDrops(at = 7)

            assertEquals(
                listOf("level:2", "level:3", "level:4", "achievement:first_session"),
                unlocks.claimed.keys.toList(),
            )
            assertTrue(unlocks.claimed.values.all { it.rolledAt == 7L })
        }

    @Test
    fun `a second run rolls nothing new, so a level-up is never paid twice`() =
        runTest {
            reachLevel(30)
            val first = rollDrops(at = 1)
            val owned = unlocks.unlocked

            assertEquals(emptyList<String>(), rollDrops(at = 2))
            assertEquals(owned, unlocks.unlocked)
            assertEquals(first.toSet(), owned.keys)
        }

    @Test
    fun `what drops is the pure roll's, given what was owned before each event`() =
        runTest {
            reachLevel(12)

            val dropped = rollDrops(at = 1)

            val owned = mutableSetOf<String>()
            val expected = (2..12).mapNotNull { level ->
                Drops.roll(DropEvent.LevelReached(level), owned)?.key?.also(owned::add)
            }
            assertEquals(expected, dropped)
        }

    @Test
    fun `a new level later rolls only that level`() =
        runTest {
            reachLevel(3)
            rollDrops(at = 1)

            reachLevel(4)
            rollDrops(at = 2)

            assertEquals(listOf("level:2", "level:3", "level:4"), unlocks.claimed.keys.toList())
            assertEquals(2L, unlocks.claimed.getValue("level:4").rolledAt)
        }

    @Test
    fun `what drops waits unseen for its reveal, and nothing dropped is never shown`() =
        runTest {
            reachLevel(20)

            val dropped = rollDrops(at = 5)

            val unseen = unlocks.observeUnseenDrops().first()
            assertEquals(dropped, unseen.map(UnseenDrop::itemKey))
            unlocks.markSeen(unseen.map { it.eventKey })
            assertEquals(emptyList<UnseenDrop>(), unlocks.observeUnseenDrops().first())
        }

    @Test
    fun `everything owned rolls the events and drops nothing`() =
        runTest {
            Drops.DROPPABLE.forEach { unlocks.own(it.key) }
            reachLevel(10)

            assertEquals(emptyList<String>(), rollDrops(at = 1))
            assertEquals(9, unlocks.claimed.size)
        }

    @Test
    fun `with nothing given, the moment is now`() =
        runTest {
            reachLevel(2)

            rollDrops()

            assertEquals(NOW, unlocks.claimed.getValue("level:2").rolledAt)
        }

    private suspend fun reachLevel(level: Int) {
        gamification.addXp(0) { level }
    }

    private companion object {
        const val NOW = 1_000_000L
    }
}
