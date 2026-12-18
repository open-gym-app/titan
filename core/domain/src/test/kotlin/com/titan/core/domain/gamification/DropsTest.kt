package com.titan.core.domain.gamification

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.UnlockedAchievement
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class DropsTest {

    private val levels = (2..2_001).map { DropEvent.LevelReached(it) }

    @Test
    fun `the event keys are the claims the store keeps`() {
        assertEquals("level:7", DropEvent.LevelReached(7).key)
        assertEquals("achievement:first_session", DropEvent.AchievementUnlocked("first_session").key)
    }

    @Test
    fun `the same event with the same things owned drops the same thing`() {
        levels.forEach { event ->
            assertEquals(Drops.roll(event, emptySet()), Drops.roll(event, emptySet()))
        }
    }

    /** Pinned: a change to the seed or the draw changes what users get for past events. */
    @Test
    fun `the seed is FNV-1a over the key`() {
        assertEquals(7905668173911848117L, Drops.seedOf(DropEvent.LevelReached(2)))
    }

    @Test
    fun `about one event in two drops something`() {
        val dropped = levels.count { Drops.roll(it, emptySet()) != null }

        assertTrue("$dropped of ${levels.size}", dropped in 900..1_100)
    }

    @Test
    fun `only droppables not owned are drawn, commons most`() {
        val drops = levels.mapNotNull { Drops.roll(it, emptySet()) }
        val byRarity = drops.groupingBy { (it.condition as UnlockCondition.Drop).rarity }.eachCount()

        assertTrue(drops.all { it in Drops.DROPPABLE })
        // Thirteen commons at 6, ten rares at 3 and seven epics at 1: 78 : 30 : 7 of 115.
        assertTrue(byRarity.toString(), byRarity.getValue(Rarity.COMMON) > byRarity.getValue(Rarity.RARE))
        assertTrue(byRarity.toString(), byRarity.getValue(Rarity.RARE) > byRarity.getValue(Rarity.EPIC))
    }

    @Test
    fun `a droppable owned is never drawn again`() {
        val owned = Drops.DROPPABLE.drop(1).map { it.key }.toSet()

        val drops = levels.mapNotNull { Drops.roll(it, owned) }.toSet()

        assertEquals(setOf(Drops.DROPPABLE.first()), drops)
    }

    @Test
    fun `every piece of gear in every slot can be found by levelling up`() {
        val owned = mutableSetOf<String>()
        Drops.eventsReached(level = Int.MAX_VALUE, achievements = emptyList())
            .also { assertEquals(Drops.LAST_DROP_LEVEL - 1, it.size) }
            .forEach { event -> Drops.roll(event, owned)?.let { owned += it.key } }

        assertEquals(Drops.DROPPABLE.map { it.key }.toSet(), owned)
        GearSlot.entries.forEach { slot ->
            val droppable = Gear.entries.filter { it.slot == slot && it.condition != UnlockCondition.FromHatch }
            assertTrue("$slot", droppable.isNotEmpty() && droppable.all { it.key in owned })
        }
    }

    @Test
    fun `once everything is owned nothing drops`() {
        val owned = Drops.DROPPABLE.map { it.key }.toSet()

        assertTrue(levels.all { Drops.roll(it, owned) == null })
    }

    @Test
    fun `the droppables are the gear and habitats not owned from hatch`() {
        assertEquals(
            Unlocks.ALL.filter { it.condition is UnlockCondition.Drop },
            Drops.DROPPABLE,
        )
        assertEquals(
            Gear.entries.filter { it.condition != UnlockCondition.FromHatch }.map { it.key } +
                listOf("trail", "sauna", "dojo", "summit"),
            Drops.DROPPABLE.map { it.key },
        )
        assertEquals(mapOf(Rarity.COMMON to 6, Rarity.RARE to 3, Rarity.EPIC to 1), Drops.WEIGHTS)
    }

    @Test
    fun `the events reached are the levels from the second, then the achievements oldest first`() {
        val achievements = listOf(
            UnlockedAchievement("b", Instant.ofEpochMilli(5)),
            UnlockedAchievement("a", Instant.ofEpochMilli(9)),
            UnlockedAchievement("c", Instant.ofEpochMilli(5)),
        )

        assertEquals(
            listOf("level:2", "level:3", "achievement:b", "achievement:c", "achievement:a"),
            Drops.eventsReached(level = 3, achievements = achievements).map { it.key },
        )
        assertEquals(emptyList<DropEvent>(), Drops.eventsReached(level = 1, achievements = emptyList()))
    }

    @Test
    fun `two events differ in seed`() {
        assertNotEquals(Drops.seedOf(DropEvent.LevelReached(2)), Drops.seedOf(DropEvent.LevelReached(3)))
    }
}
