package com.titan.core.domain.gamification

import com.titan.core.domain.model.CollectionCount
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.InventoryItem
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.ItemOrigin
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.Unlockable

/**
 * The inventory's bag, worked out from what is stored: every piece of gear or habitat, owned or
 * not, which one is new, what is worn, how the bag filters, counts and sorts. Pure: the screen
 * only draws what this returns.
 */
object InventoryBag {

    /** Every piece of gear, in catalogue order, for a titan wearing [loadout] (slot key to gear key). */
    fun gear(
        owned: List<OwnedItem>,
        loadout: Map<String, String>,
    ): List<InventoryItem> {
        val worn = Gear.wornIn(loadout).toSet()
        return Gear.entries.map { item(it, owned, active = it in worn) }
    }

    /** Every habitat, in catalogue order, for a titan showing [backdrop]. */
    fun habitats(
        owned: List<OwnedItem>,
        backdrop: String?,
    ): List<InventoryItem> = Habitat.entries.map { item(it, owned, active = it.key == backdrop) }

    /** The pieces worn on [slot], or every one for null. */
    fun filter(
        items: List<InventoryItem>,
        slot: GearSlot?,
    ): List<InventoryItem> = if (slot == null) items else items.filter { it.slot == slot }

    /** How much of the bag, then of each slot, is owned: "All 8/29", "Head 3/6"... */
    fun counts(items: List<InventoryItem>): List<CollectionCount> =
        listOf(count(null, items)) + GearSlot.entries.map { slot -> count(slot, items.filter { it.slot == slot }) }

    /**
     * [items] in [sort] order. Owned before not owned either way, so what the user has comes first,
     * and catalogue order breaks every tie, so the order never moves on its own.
     */
    fun sort(
        items: List<InventoryItem>,
        sort: InventorySort,
    ): List<InventoryItem> {
        val byOwned = compareByDescending<InventoryItem> { it.owned }
        return when (sort) {
            InventorySort.RARITY -> items.sortedWith(byOwned.thenByDescending { it.rarity?.ordinal ?: -1 })
            InventorySort.RECENT -> items.sortedWith(byOwned.thenByDescending { it.acquiredAt ?: Long.MIN_VALUE })
        }
    }

    /**
     * The loadout a titan wearing [loadout] would have with [gear] on: it takes its slot, and
     * whatever was there comes off. What the piece sheet previews, and what wearing it stores.
     */
    fun wearing(
        loadout: Map<String, String>,
        gear: Gear,
    ): Map<String, String> = loadout + (gear.slot.key to gear.key)

    /** The piece worn on each slot of [loadout], for the slot buttons; a slot left empty is missing. */
    fun wornBySlot(loadout: Map<String, String>): Map<GearSlot, Gear> = Gear.wornIn(loadout).associateBy { it.slot }

    /** How many stored pieces are still new. */
    fun newCount(items: List<InventoryItem>): Int = items.count { it.isNew }

    private fun item(
        unlockable: Unlockable,
        owned: List<OwnedItem>,
        active: Boolean,
    ): InventoryItem {
        val row = owned.firstOrNull { it.key == unlockable.key }
        val fromHatch = unlockable.condition == UnlockCondition.FromHatch
        return InventoryItem(
            item = unlockable,
            owned = fromHatch || row != null,
            acquiredAt = if (fromHatch) null else row?.acquiredAt,
            origin = when {
                fromHatch -> ItemOrigin.FromHatch
                row != null -> ItemOrigin.of(row.origin)
                else -> null
            },
            isNew = !fromHatch && row != null && row.seenAt == null,
            active = active,
        )
    }

    private fun count(
        slot: GearSlot?,
        items: List<InventoryItem>,
    ): CollectionCount = CollectionCount(slot, owned = items.count { it.owned }, total = items.size)
}
