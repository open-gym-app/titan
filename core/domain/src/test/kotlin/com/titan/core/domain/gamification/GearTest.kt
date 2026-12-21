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
            listOf(
                "headband", "crown", "cap", "beanie", "helmet", "laurel",
                "shades", "goggles", "glasses", "eye_patch", "monocle", "star_shades",
                "scarf", "bandana", "whistle", "towel", "chain", "medal",
                "backpack", "yoga_mat", "cape", "wings", "jetpack",
                "chalk", "gloves", "wraps", "shaker", "kettlebell", "boxing_gloves",
            ),
            Gear.entries.map { it.key },
        )
        assertEquals(listOf("head", "eyes", "neck", "back", "hands"), GearSlot.entries.map { it.key })
    }

    @Test
    fun `every slot has a choice of at least five pieces, listed slot by slot`() {
        val bySlot = Gear.entries.groupBy { it.slot }

        assertEquals(GearSlot.entries, bySlot.keys.toList())
        bySlot.forEach { (slot, pieces) -> assertTrue("$slot has ${pieces.size}", pieces.size >= MIN_PER_SLOT) }
        assertEquals(Gear.entries, Gear.entries.sortedBy { it.slot.ordinal })
    }

    @Test
    fun `every slot has a common piece to find, and the rarer ones are spread across slots`() {
        GearSlot.entries.forEach { slot ->
            val drops = Gear.entries.filter { it.slot == slot }.map { it.condition }
            assertTrue("$slot", UnlockCondition.Drop(Rarity.COMMON) in drops)
            assertTrue(
                "$slot",
                drops.any { it == UnlockCondition.Drop(Rarity.RARE) || it == UnlockCondition.Drop(Rarity.EPIC) },
            )
        }
        assertEquals(
            GearSlot.entries.toSet(),
            Gear.entries.filter { it.condition == UnlockCondition.Drop(Rarity.EPIC) }.map { it.slot }.toSet(),
        )
    }

    @Test
    fun `gear keys are unique`() {
        assertEquals(Gear.entries.size, Gear.entries.map { it.key }.toSet().size)
    }

    @Test
    fun `each piece goes on its part of the body`() {
        assertEquals(GearSlot.HEAD, Gear.CROWN.slot)
        assertEquals(GearSlot.HEAD, Gear.HELMET.slot)
        assertEquals(GearSlot.EYES, Gear.MONOCLE.slot)
        assertEquals(GearSlot.NECK, Gear.MEDAL.slot)
        assertEquals(GearSlot.NECK, Gear.WHISTLE.slot)
        assertEquals(GearSlot.BACK, Gear.JETPACK.slot)
        assertEquals(GearSlot.HANDS, Gear.KETTLEBELL.slot)
    }

    @Test
    fun `headband, crown and shades are owned from hatch, the rest drop`() {
        assertEquals(listOf(Gear.HEADBAND, Gear.CROWN, Gear.SHADES), Gear.entries.filter { it.isOwned(emptySet()) })
        assertTrue(
            Gear.entries.filter {
                it.condition != UnlockCondition.FromHatch
            }.all { it.condition is UnlockCondition.Drop },
        )
        assertTrue(Gear.CAPE.isOwned(setOf("cape")))
    }

    @Test
    fun `each droppable piece has its rarity`() {
        fun keysOf(rarity: Rarity) = Gear.entries.filter { it.condition == UnlockCondition.Drop(rarity) }.map { it.key }

        assertEquals(
            listOf(
                "cap", "beanie", "goggles", "glasses", "scarf", "bandana",
                "whistle", "backpack", "yoga_mat", "chalk", "gloves", "wraps",
            ),
            keysOf(Rarity.COMMON),
        )
        assertEquals(
            listOf("helmet", "eye_patch", "monocle", "towel", "chain", "cape", "shaker", "kettlebell"),
            keysOf(Rarity.RARE),
        )
        assertEquals(listOf("laurel", "star_shades", "medal", "wings", "jetpack", "boxing_gloves"), keysOf(Rarity.EPIC))
    }

    @Test
    fun `an unknown key or a habitat is no gear`() {
        assertEquals(Gear.CAPE, Gear.byKey("cape"))
        assertEquals(Gear.JETPACK, Gear.byKey("jetpack"))
        assertNull(Gear.byKey("rocket_boots"))
        assertNull(Gear.byKey("pool"))
    }

    @Test
    fun `the supplies list the pieces slot by slot, owned first, with the worn ones marked`() {
        val entries = Gear.entriesFor(
            unlocked = setOf("cape", "laurel"),
            loadout = mapOf("head" to "laurel", "back" to "cape"),
        )

        assertEquals(Gear.entries.size, entries.size)
        assertEquals(
            listOf(Gear.HEADBAND, Gear.CROWN, Gear.LAUREL, Gear.CAP, Gear.BEANIE, Gear.HELMET),
            entries.filter { it.gear.slot == GearSlot.HEAD }.map { it.gear },
        )
        assertEquals(
            listOf(Gear.CAPE, Gear.BACKPACK, Gear.YOGA_MAT, Gear.WINGS, Gear.JETPACK),
            entries.filter { it.gear.slot == GearSlot.BACK }.map { it.gear },
        )
        assertEquals(entries, entries.sortedBy { it.gear.slot.ordinal })
        assertEquals(listOf(Gear.LAUREL, Gear.CAPE), entries.filter { it.worn }.map { it.gear })
        assertEquals(5, entries.count { it.owned })
    }

    @Test
    fun `the supplies mark at most one worn piece per slot`() {
        val entries = Gear.entriesFor(
            unlocked = Gear.entries.map { it.key }.toSet(),
            loadout = mapOf(
                "head" to "helmet",
                "eyes" to "monocle",
                "neck" to "chain",
                "back" to "wings",
                "hands" to "wraps",
            ),
        )

        GearSlot.entries.forEach { slot ->
            assertEquals(1, entries.count { it.worn && it.gear.slot == slot })
        }
    }

    @Test
    fun `what is worn is read slot by slot, skipping a piece in a slot not its own and unknown keys`() {
        val worn = Gear.wornIn(
            mapOf(
                "back" to "cape",
                "head" to "crown",
                "hands" to "shades",
                "neck" to "rocket_boots",
                "tail" to "medal",
            ),
        )

        assertEquals(listOf(Gear.CROWN, Gear.CAPE), worn)
    }

    private companion object {
        const val MIN_PER_SLOT = 5
    }
}
