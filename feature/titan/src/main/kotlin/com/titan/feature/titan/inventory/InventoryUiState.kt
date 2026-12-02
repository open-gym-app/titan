package com.titan.feature.titan.inventory

import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanPlace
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
     * @property place where to draw the titan: where its activity happens, else its home.
     * @property fuelLow whether fuel is the vital to flag, drawn in the accent.
     * @property pantry every food, stocked first.
     * @property gear every piece, owned first.
     * @property places every place, owned first.
     */
    data class Ready(
        val name: String?,
        val speciesId: String,
        val activity: TitanActivity,
        val place: TitanPlace?,
        val head: String?,
        val face: String?,
        val fuel: Int,
        val fuelLow: Boolean,
        val tab: SuppliesTab,
        val pantry: List<PantryEntry>,
        val gear: List<GearEntry>,
        val places: List<PlaceEntry>,
    ) : InventoryUiState

    /** A place as a row draws it. */
    data class PlaceEntry(
        val place: TitanPlace,
        val owned: Boolean,
        val home: Boolean,
    )
}

/** What the inventory can be asked to do. */
sealed interface InventoryEvent {
    data class SelectTab(val tab: SuppliesTab) : InventoryEvent
    data class Feed(val foodId: String) : InventoryEvent
    data class ToggleGear(val gearKey: String) : InventoryEvent
    data class ToggleHome(val placeKey: String) : InventoryEvent
}
