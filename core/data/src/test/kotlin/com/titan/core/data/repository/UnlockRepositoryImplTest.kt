package com.titan.core.data.repository

import app.cash.turbine.test
import com.titan.core.data.db.RoomTestBase
import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.domain.repository.UnlockRepository.ClaimResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class UnlockRepositoryImplTest : RoomTestBase() {

    private val repository by lazy { UnlockRepositoryImpl(db.petUnlockDao()) }

    @Test
    fun `a claim rolls once, owns what dropped and stamps it with the moment`() =
        runBlocking {
            var rolls = 0
            val roll: (Set<String>) -> String? = {
                rolls++
                "sauna"
            }

            assertEquals(ClaimResult.Rolled("sauna"), repository.claimDrop(DropEvent.LevelReached(2), at = 7, roll))
            assertEquals(ClaimResult.AlreadyClaimed, repository.claimDrop(DropEvent.LevelReached(2), at = 8, roll))

            assertEquals(1, rolls)
            assertEquals(setOf("sauna"), repository.observeUnlocked().first())
            assertEquals(7L, longAt("SELECT unlocked_at FROM pet_unlock WHERE `key` = 'sauna'"))
            assertEquals(setOf("level:2"), repository.claimedEvents())
        }

    @Test
    fun `a dropped piece is owned with the event that dropped it, new until it is first opened`() =
        runBlocking {
            repository.claimDrop(DropEvent.AchievementUnlocked("ten_sessions"), at = 7) { "cape" }

            assertEquals(
                listOf(OwnedItem("cape", 7, "achievement:ten_sessions", null)),
                repository.observeOwned().first(),
            )

            repository.markItemSeen("cape", at = 9)
            repository.markItemSeen("cape", at = 11)
            repository.markItemSeen("crown", at = 11)

            assertEquals(listOf(OwnedItem("cape", 7, "achievement:ten_sessions", 9)), repository.observeOwned().first())
        }

    @Test
    fun `the roll is handed every key owned`() =
        runBlocking {
            repository.claimDrop(DropEvent.LevelReached(2), at = 1) { "cap" }
            var seen: Set<String>? = null

            repository.claimDrop(DropEvent.AchievementUnlocked("first_session"), at = 2) { owned ->
                seen = owned
                null
            }

            assertEquals(setOf("cap"), seen)
        }

    @Test
    fun `a roll that drops nothing is claimed, owns nothing and is never shown`() =
        runBlocking {
            assertEquals(ClaimResult.Rolled(null), repository.claimDrop(DropEvent.LevelReached(3), at = 1) { null })

            assertEquals(emptySet<String>(), repository.observeUnlocked().first())
            assertEquals(setOf("level:3"), repository.claimedEvents())
            assertEquals(emptyList<UnseenDrop>(), repository.observeUnseenDrops().first())
        }

    @Test
    fun `a key dropped again keeps the moment it was first owned`() =
        runBlocking {
            repository.claimDrop(DropEvent.LevelReached(2), at = 1) { "cap" }
            repository.claimDrop(DropEvent.LevelReached(3), at = 2) { "cap" }

            assertEquals(1L, longAt("SELECT unlocked_at FROM pet_unlock WHERE `key` = 'cap'"))
        }

    @Test
    fun `unseen drops are observed oldest first until each is marked seen`() =
        runBlocking {
            repository.observeUnseenDrops().test {
                assertEquals(emptyList<UnseenDrop>(), awaitItem())
                repository.claimDrop(DropEvent.LevelReached(3), at = 5) { "cape" }
                assertEquals(listOf(UnseenDrop("level:3", "cape", 5)), awaitItem())
                repository.claimDrop(DropEvent.LevelReached(2), at = 4) { "pool" }
                assertEquals(
                    listOf(UnseenDrop("level:2", "pool", 4), UnseenDrop("level:3", "cape", 5)),
                    awaitItem(),
                )
                repository.markSeen(listOf("level:2"))
                assertEquals(listOf(UnseenDrop("level:3", "cape", 5)), awaitItem())
                repository.markSeen(listOf("level:3"))
                assertEquals(emptyList<UnseenDrop>(), awaitItem())
                repository.claimDrop(DropEvent.LevelReached(4), at = 6) { "cap" }
                assertEquals(1, awaitItem().size)
                repository.claimDrop(DropEvent.LevelReached(5), at = 7) { "scarf" }
                assertEquals(2, awaitItem().size)
                repository.markSeen(listOf("level:4", "level:5"))
                assertEquals(emptyList<UnseenDrop>(), awaitItem())
                cancelAndIgnoreRemainingEvents()
            }
            repository.markSeen(listOf("level:99"))
        }

    private fun longAt(sql: String): Long =
        db.query(sql, emptyArray()).use {
            it.moveToFirst()
            it.getLong(0)
        }
}
