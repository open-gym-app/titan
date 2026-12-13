package com.titan.feature.titan.inventory

import com.titan.core.domain.model.GearEntry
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
     * @property habitat the key of the habitat it wears, drawn behind it, or null for none.
     * @property fuelLow whether fuel is low, drawn in the accent.
     * @property pantry every food, stocked first.
     * @property gear every piece worn on the body, owned first.
     * @property habitats every habitat, owned first: gear too, listed on their own tab.
     */
    data class Ready(
        val name: String?,
        val speciesId: String,
        val activity: TitanActivity,
        val habitat: String?,
        val head: String?,
        val face: String?,
        val fuel: Int,
        val fuelLow: Boolean,
        val tab: SuppliesTab,
        val pantry: List<PantryEntry>,
        val gear: List<GearEntry>,
        val habitats: List<GearEntry>,
    ) : InventoryUiState
}

/** What the inventory can be asked to do. */
sealed interface InventoryEvent {
    data class SelectTab(val tab: SuppliesTab) : InventoryEvent
    data class Feed(val foodId: String) : InventoryEvent

    /** Wears the piece, or takes it off if worn. A habitat is gear, so this toggles habitats too. */
    data class ToggleGear(val gearKey: String) : InventoryEvent
}
