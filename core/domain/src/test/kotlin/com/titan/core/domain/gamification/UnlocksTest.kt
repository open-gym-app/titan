package com.titan.core.domain.gamification

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.UnlockProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UnlocksTest {

    /** The keys the places were stored under before they were gear, so an earned one stays owned. */
    @Test
    fun `the habitats are gear, under the keys the places had`() {
        assertEquals(
            listOf("track", "rack", "pool", "ring", "sauna", "trail", "dojo", "summit"),
            Gear.entries.filter { it.slot == GearSlot.HABITAT }.map { it.key },
        )
    }

    @Test
    fun `the four starting habitats are owned from hatch, the other four are earned`() {
        val habitats = Gear.entries.filter { it.slot == GearSlot.HABITAT }

        assertEquals(
            listOf(Gear.TRACK, Gear.RACK, Gear.POOL, Gear.RING),
            habitats.filter { it.isOwned(emptySet()) },
        )
        assertEquals(
            listOf(Gear.TRACK, Gear.RACK, Gear.POOL, Gear.RING, Gear.DOJO),
            habitats.filter { it.isOwned(setOf("dojo", "a_newer_unlock")) },
        )
    }

    @Test
    fun `each condition is met at its threshold and not one below`() {
        assertTrue(UnlockCondition.StreakWeeks(8).isMetBy(progress(streak = 8)))
        assertFalse(UnlockCondition.StreakWeeks(8).isMetBy(progress(streak = 7)))

        assertTrue(UnlockCondition.DistanceKm(100).isMetBy(progress(distance = 10_000_000)))
        assertFalse(UnlockCondition.DistanceKm(100).isMetBy(progress(distance = 9_999_999)))

        assertTrue(UnlockCondition.SparsWon(10).isMetBy(progress(spars = 10)))
        assertFalse(UnlockCondition.SparsWon(10).isMetBy(progress(spars = 9)))

        assertTrue(UnlockCondition.Level(100).isMetBy(progress(level = 100)))
        assertFalse(UnlockCondition.Level(100).isMetBy(progress(level = 99)))

        assertTrue(UnlockCondition.FromHatch.isMetBy(progress()))
    }

    @Test
    fun `legend rank is the summit's level`() {
        assertEquals(UnlockCondition.Level(LevelTitles.LEGEND.fromLevel), Gear.SUMMIT.condition)
    }

    @Test
    fun `only earned gear that is not owned from hatch is stored`() {
        assertEquals(emptyList<String>(), Unlocks.earned(progress()).map { it.key })
        assertEquals(
            listOf("chalk", "cap", "cape", "scarf", "medal", "sauna", "trail", "dojo", "summit"),
            Unlocks.earned(progress(streak = 12, distance = Long.MAX_VALUE, spars = 10, level = 120)).map { it.key },
        )
    }

    @Test
    fun `no two unlockables share a key`() {
        assertEquals(Unlocks.ALL.size, Unlocks.ALL.map { it.key }.toSet().size)
    }

    private fun progress(
        streak: Int = 0,
        distance: Long = 0,
        level: Int = 1,
        spars: Int = 0,
    ) = UnlockProgress(bestStreakWeeks = streak, distanceCentimetres = distance, level = level, sparsWon = spars)
}
