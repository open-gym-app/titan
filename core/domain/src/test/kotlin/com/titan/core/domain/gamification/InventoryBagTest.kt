package com.titan.core.domain.gamification

import com.titan.core.domain.model.CollectionCount
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.ItemOrigin
import com.titan.core.domain.model.OwnedItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InventoryBagTest {

    private val owned = listOf(
        OwnedItem("cape", acquiredAt = 300, origin = "level:12", seenAt = null),
        OwnedItem("beanie", acquiredAt = 100, origin = "achievement:ten_sessions", seenAt = 150),
        OwnedItem("laurel", acquiredAt = 200, origin = null, seenAt = 200),
        OwnedItem("sauna", acquiredAt = 50, origin = "level:3", seenAt = null),
        OwnedItem("rocket_boots", acquiredAt = 10, origin = "level:2", seenAt = null),
    )
    private val loadout = mapOf("head" to "laurel", "back" to "cape")

    @Test
    fun `every piece is listed once, owned from hatch or a stored row, with where it came from`() {
        val bag = InventoryBag.gear(owned, loadout)

        assertEquals(Gear.entries, bag.map { it.item })
        val crown = bag.single { it.item == Gear.CROWN }
        assertTrue(crown.owned)
        assertEquals(ItemOrigin.FromHatch, crown.origin)
        assertNull(crown.acquiredAt)
        val cape = bag.single { it.item == Gear.CAPE }
        assertEquals(ItemOrigin.Level(12), cape.origin)
        assertEquals(300L, cape.acquiredAt)
        assertEquals(ItemOrigin.Achievement("ten_sessions"), bag.single { it.item == Gear.BEANIE }.origin)
        assertEquals(ItemOrigin.Earned, bag.single { it.item == Gear.LAUREL }.origin)
        val jetpack = bag.single { it.item == Gear.JETPACK }
        assertFalse(jetpack.owned)
        assertNull(jetpack.origin)
        assertNull(jetpack.acquiredAt)
    }

    @Test
    fun `a stored piece is new until it is seen, and a piece from hatch never is`() {
        val bag = InventoryBag.gear(owned, loadout)

        assertEquals(listOf(Gear.CAPE), bag.filter { it.isNew }.map { it.item })
        assertEquals(1, InventoryBag.newCount(bag))
        assertEquals(listOf(Habitat.SAUNA), InventoryBag.habitats(owned, null).filter { it.isNew }.map { it.item })
    }

    @Test
    fun `what the titan wears and shows is marked, one piece per slot`() {
        val bag = InventoryBag.gear(owned, loadout + ("eyes" to "cape"))

        assertEquals(listOf(Gear.LAUREL, Gear.CAPE), bag.filter { it.active }.map { it.item })
        assertEquals(listOf(Habitat.SAUNA), InventoryBag.habitats(owned, "sauna").filter { it.active }.map { it.item })
    }

    @Test
    fun `a slot filters the bag to its pieces, and none keeps them all`() {
        val bag = InventoryBag.gear(owned, loadout)

        assertEquals(bag, InventoryBag.filter(bag, null))
        assertEquals(
            listOf(Gear.HEADBAND, Gear.CROWN, Gear.CAP, Gear.BEANIE, Gear.HELMET, Gear.LAUREL),
            InventoryBag.filter(bag, GearSlot.HEAD).map { it.item },
        )
        GearSlot.entries.forEach { slot -> assertTrue(InventoryBag.filter(bag, slot).all { it.slot == slot }) }
    }

    @Test
    fun `the counts say how much of the bag and of each slot is owned`() {
        val counts = InventoryBag.counts(InventoryBag.gear(owned, loadout))

        assertEquals(
            listOf(
                CollectionCount(null, owned = 6, total = 29),
                CollectionCount(GearSlot.HEAD, owned = 4, total = 6),
                CollectionCount(GearSlot.EYES, owned = 1, total = 6),
                CollectionCount(GearSlot.NECK, owned = 0, total = 6),
                CollectionCount(GearSlot.BACK, owned = 1, total = 5),
                CollectionCount(GearSlot.HANDS, owned = 0, total = 6),
            ),
            counts,
        )
    }

    @Test
    fun `by rarity, owned pieces come first, each half rarest first, ties in catalogue order`() {
        val sorted = InventoryBag.sort(
            InventoryBag.filter(InventoryBag.gear(owned, loadout), GearSlot.HEAD),
            InventorySort.RARITY,
        )

        assertEquals(
            listOf(Gear.LAUREL, Gear.BEANIE, Gear.HEADBAND, Gear.CROWN, Gear.HELMET, Gear.CAP),
            sorted.map { it.item },
        )
    }

    @Test
    fun `by most recent, the latest found come first, then what a titan hatches with, then the rest`() {
        val sorted = InventoryBag.sort(InventoryBag.gear(owned, loadout), InventorySort.RECENT)

        assertEquals(
            listOf(Gear.CAPE, Gear.LAUREL, Gear.BEANIE, Gear.HEADBAND, Gear.CROWN, Gear.SHADES, Gear.CAP),
            sorted.take(7).map { it.item },
        )
        assertTrue(sorted.drop(6).none { it.owned })
    }

    @Test
    fun `wearing a piece swaps it into its slot and leaves the other slots`() {
        val after = InventoryBag.wearing(loadout, Gear.HELMET)

        assertEquals(mapOf("head" to "helmet", "back" to "cape"), after)
        assertEquals(mapOf(GearSlot.HEAD to Gear.HELMET, GearSlot.BACK to Gear.CAPE), InventoryBag.wornBySlot(after))
        assertEquals(after, InventoryBag.wearing(after, Gear.HELMET))
    }
}
