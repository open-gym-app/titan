package com.titan.feature.titan.inventory

import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.HabitatEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanActivity
import com.titan.feature.titan.tab.SuppliesTab

/** What the inventory shows. */
sealed interface InventoryUiState {

    data object Loading : InventoryUiState

    /** No titan: released while the screen was open, or never hatched. Nothing to supply. */
    data object NoTitan : InventoryUiState

    /**
     * The active titan's supplies, one row each, with the titan above them.
     *
     * @property name the nickname, or null to show the species' name.
     * @property habitat the key of the habitat chosen as its backdrop, drawn behind it, or null for
     *   none.
     * @property worn the keys of the gear it wears, one per body slot, drawn on it.
     * @property fuelLow whether fuel is low, drawn in the accent.
     * @property pantry every food, stocked first.
     * @property gear every piece of gear, owned first, each with the body slot it goes on.
     * @property habitats every habitat, owned first, the backdrop marked.
     */
    data class Ready(
        val name: String?,
        val speciesId: String,
        val activity: TitanActivity,
        val habitat: String?,
        val worn: List<String>,
        val fuel: Int,
        val fuelLow: Boolean,
        val tab: SuppliesTab,
        val pantry: List<PantryEntry>,
        val gear: List<GearEntry>,
        val habitats: List<HabitatEntry>,
    ) : InventoryUiState
}

/** What the inventory can be asked to do. */
sealed interface InventoryEvent {
    data class SelectTab(val tab: SuppliesTab) : InventoryEvent
    data class Feed(val foodId: String) : InventoryEvent

    /** Wears the piece on its body slot, or takes it off if worn. */
    data class ToggleGear(val gearKey: String) : InventoryEvent

    /** Shows the habitat behind the titan, or clears the backdrop if it is the one shown. */
    data class ToggleBackdrop(val habitatKey: String) : InventoryEvent
}
