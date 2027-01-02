// proof:target core/domain
package com.titan.core.domain.gamification

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.ItemOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** `gamification/drops-are-new-and-repeatable` for every event there is. */
class DropsProof {

    private val levels = (2..Drops.LAST_DROP_LEVEL).map(DropEvent::LevelReached)
    private val achievements = Achievements.ALL.map { DropEvent.AchievementUnlocked(it.id) }

    @Test
    fun `each event drops something new, and the same again`() {
        val owned = mutableSetOf<String>()
        for (event in levels + achievements) {
            val dropped = Drops.roll(event, owned)
            assertEquals(dropped, Drops.roll(event, owned.toSet()))
            if (dropped != null) assertTrue(owned.add(dropped.key))
        }
        assertEquals(Drops.DROPPABLE.map { it.key }.toSet(), owned)
        assertFalse((levels + achievements).any { Drops.roll(it, owned) != null })
    }

    @Test
    fun `a key names the event that wrote it`() {
        levels.forEach { assertEquals(ItemOrigin.Level(it.level), ItemOrigin.of(it.key)) }
        achievements.forEach { assertEquals(ItemOrigin.Achievement(it.achievementId), ItemOrigin.of(it.key)) }
    }
}
