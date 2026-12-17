package com.titan.feature.titan.inventory

import com.titan.core.domain.model.CollectionCount
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.InventoryItem
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.TitanActivity
import com.titan.core.ui.component.titan.TitanLook

/** The inventory's tabs: the gear bag, the backdrops, and the food the titan eats. */
enum class InventoryTab { GEAR, BACKDROPS, FOOD }

/** What the inventory shows. */
sealed interface InventoryUiState {

    data object Loading : InventoryUiState

    /** No titan: released while the screen was open, or never hatched. Nothing to dress. */
    data object NoTitan : InventoryUiState

    /**
     * The active titan dressed at the top, and the bag below.
     *
     * @property name the nickname, or null to show the form's name.
     * @property form the form the titan has taken, or null for a species this build cannot draw.
     * @property steadfast whether its titan form wears the steadfast trim.
     * @property habitat the key of the backdrop drawn behind it, or null for none.
     * @property worn the keys of the gear it wears, drawn on it.
     * @property wornBySlot the piece on each body slot; a slot left empty is missing.
     * @property slot the slot the gear bag is filtered to, or null for every slot.
     * @property counts how much of the bag, then of each slot, is owned, for the filter chips.
     * @property bag the gear (filtered and sorted) or the backdrops (sorted) of [tab].
     * @property pantry every food, stocked first, for the food tab.
     * @property sheet the piece opened, or null.
     */
    data class Ready(
        val name: String?,
        val speciesId: String,
        val activity: TitanActivity,
        val habitat: String?,
        val worn: List<String>,
        val wornBySlot: Map<GearSlot, Gear>,
        val fuel: Int,
        val fuelLow: Boolean,
        val tab: InventoryTab,
        val slot: GearSlot?,
        val sort: InventorySort,
        val counts: List<CollectionCount>,
        val bag: List<InventoryItem>,
        val pantry: List<PantryEntry>,
        val sheet: PieceSheet?,
        val form: PetForm? = null,
        val steadfast: Boolean = false,
    ) : InventoryUiState {
        /** How it is drawn, on the stage, in the slots and in a piece's sheet. */
        val look: TitanLook get() = TitanLook(form, worn, steadfast)
    }
}

/**
 * One piece opened from the bag.
 *
 * @property previewWorn the gear the titan would wear with it on: what the sheet draws before the
 *   user equips it.
 * @property previewHabitat the backdrop the sheet draws behind the titan: the piece itself, for a
 *   backdrop.
 */
data class PieceSheet(
    val item: InventoryItem,
    val previewWorn: List<String>,
    val previewHabitat: String?,
)

/** What the inventory can be asked to do. */
sealed interface InventoryEvent {
    data class SelectTab(val tab: InventoryTab) : InventoryEvent

    /** Filters the gear bag to [slot], or to every slot for null; from a chip or a slot button. */
    data class SelectSlot(val slot: GearSlot?) : InventoryEvent

    data class SelectSort(val sort: InventorySort) : InventoryEvent

    /** Opens the piece's sheet; a new piece is seen from then on. */
    data class Open(val key: String) : InventoryEvent

    data object CloseSheet : InventoryEvent

    /** Wears the piece in its slot (replacing what was there), or shows the backdrop. */
    data class Equip(val key: String) : InventoryEvent

    /** Takes the piece off, or clears the backdrop. */
    data class Remove(val key: String) : InventoryEvent

    data class Feed(val foodId: String) : InventoryEvent
}
