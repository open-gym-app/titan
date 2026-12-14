package com.titan.core.domain.gamification

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.UnlockCondition
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GearTest {

    @Test
    fun `the gear and slot keys are the ones a loadout row stores`() {
        assertEquals(
            listOf("headband", "shades", "crown", "cap", "scarf", "chalk", "cape", "medal"),
            Gear.entries.map { it.key },
        )
        assertEquals(listOf("head", "eyes", "neck", "back", "hands"), GearSlot.entries.map { it.key })
    }

    @Test
    fun `each piece goes on its part of the body`() {
        assertEquals(
            mapOf(
                Gear.HEADBAND to GearSlot.HEAD,
                Gear.SHADES to GearSlot.EYES,
                Gear.CROWN to GearSlot.HEAD,
                Gear.CAP to GearSlot.HEAD,
                Gear.SCARF to GearSlot.NECK,
                Gear.CHALK to GearSlot.HANDS,
                Gear.CAPE to GearSlot.BACK,
                Gear.MEDAL to GearSlot.NECK,
            ),
            Gear.entries.associateWith { it.slot },
        )
    }

    @Test
    fun `headband, shades and crown are owned from hatch, the rest drop`() {
        assertEquals(listOf(Gear.HEADBAND, Gear.SHADES, Gear.CROWN), Gear.entries.filter { it.isOwned(emptySet()) })
        assertTrue(Gear.CAPE.isOwned(setOf("cape")))
    }

    @Test
    fun `each droppable piece has its rarity`() {
        assertEquals(UnlockCondition.Drop(Rarity.COMMON), Gear.CAP.condition)
        assertEquals(UnlockCondition.Drop(Rarity.COMMON), Gear.SCARF.condition)
        assertEquals(UnlockCondition.Drop(Rarity.COMMON), Gear.CHALK.condition)
        assertEquals(UnlockCondition.Drop(Rarity.RARE), Gear.CAPE.condition)
        assertEquals(UnlockCondition.Drop(Rarity.EPIC), Gear.MEDAL.condition)
    }

    @Test
    fun `an unknown key or a habitat is no gear`() {
        assertEquals(Gear.CAPE, Gear.byKey("cape"))
        assertNull(Gear.byKey("jetpack"))
        assertNull(Gear.byKey("pool"))
    }

    @Test
    fun `the supplies list the pieces owned first, with the worn ones marked`() {
        val entries = Gear.entriesFor(
            unlocked = setOf("cape"),
            loadout = mapOf("head" to "crown", "back" to "cape"),
        )

        assertEquals(
            listOf(Gear.HEADBAND, Gear.SHADES, Gear.CROWN, Gear.CAPE, Gear.CAP, Gear.SCARF, Gear.CHALK, Gear.MEDAL),
            entries.map { it.gear },
        )
        assertEquals(listOf(Gear.CROWN, Gear.CAPE), entries.filter { it.worn }.map { it.gear })
        assertEquals(4, entries.count { it.owned })
    }

    @Test
    fun `what is worn is read slot by slot, skipping a piece in a slot not its own and unknown keys`() {
        val worn = Gear.wornIn(
            mapOf(
                "back" to "cape",
                "head" to "crown",
                "hands" to "shades",
                "neck" to "jetpack",
                "tail" to "medal",
            ),
        )

        assertEquals(listOf(Gear.CROWN, Gear.CAPE), worn)
    }
}
