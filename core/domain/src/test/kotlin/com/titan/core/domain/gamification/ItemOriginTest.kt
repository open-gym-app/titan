package com.titan.core.domain.gamification

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.ItemOrigin
import org.junit.Assert.assertEquals
import org.junit.Test

class ItemOriginTest {

    @Test
    fun `a stored drop event reads back as the level or achievement it was`() {
        assertEquals(ItemOrigin.Level(12), ItemOrigin.of(DropEvent.LevelReached(12).key))
        assertEquals(
            ItemOrigin.Achievement("ten_sessions"),
            ItemOrigin.of(DropEvent.AchievementUnlocked("ten_sessions").key),
        )
    }

    @Test
    fun `no event, or one this build cannot read, is earned`() {
        listOf(null, "", "level:", "level:twelve", "achievement:", "quest:weekly").forEach {
            assertEquals(it.toString(), ItemOrigin.Earned, ItemOrigin.of(it))
        }
    }
}
