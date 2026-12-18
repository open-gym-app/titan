package com.titan.core.domain.gamification

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.UnlockCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class UnlocksTest {

    /** The keys the places were stored under before they were gear, so an owned one stays owned. */
    @Test
    fun `the habitats keep the keys the places had`() {
        assertEquals(
            listOf("track", "rack", "pool", "ring", "trail", "sauna", "dojo", "summit"),
            Habitat.entries.map { it.key },
        )
    }

    @Test
    fun `the four starting habitats are owned from hatch, the other four drop`() {
        assertEquals(
            listOf(Habitat.TRACK, Habitat.RACK, Habitat.POOL, Habitat.RING),
            Habitat.entries.filter { it.isOwned(emptySet()) },
        )
        assertEquals(UnlockCondition.Drop(Rarity.COMMON), Habitat.TRAIL.condition)
        assertEquals(UnlockCondition.Drop(Rarity.RARE), Habitat.SAUNA.condition)
        assertEquals(UnlockCondition.Drop(Rarity.RARE), Habitat.DOJO.condition)
        assertEquals(UnlockCondition.Drop(Rarity.EPIC), Habitat.SUMMIT.condition)
    }

    @Test
    fun `gear and habitats share one key space with no key twice`() {
        assertEquals(Gear.entries + Habitat.entries, Unlocks.ALL)
        assertEquals(Unlocks.ALL.size, Unlocks.ALL.map { it.key }.toSet().size)
        assertEquals(Habitat.DOJO, Unlocks.byKey("dojo"))
        assertEquals(Gear.CAP, Unlocks.byKey("cap"))
        assertNull(Unlocks.byKey("rocket_boots"))
        assertNull(Habitat.byKey("cap"))
    }

    @Test
    fun `the habitat list shows the owned ones first, with the backdrop marked`() {
        val entries = Habitat.entriesFor(unlocked = setOf("dojo"), backdrop = "pool")

        assertEquals(
            listOf(
                Habitat.TRACK,
                Habitat.RACK,
                Habitat.POOL,
                Habitat.RING,
                Habitat.DOJO,
                Habitat.TRAIL,
                Habitat.SAUNA,
                Habitat.SUMMIT,
            ),
            entries.map { it.habitat },
        )
        assertEquals(listOf(Habitat.POOL), entries.filter { it.shown }.map { it.habitat })
        assertEquals(5, entries.count { it.owned })
    }
}
