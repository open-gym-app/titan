package com.titan.feature.titan.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.titan.feature.titan.inventory.InventoryRoute
import com.titan.feature.titan.roster.RosterRoute
import com.titan.feature.titan.tab.TitanTabRoute
import kotlinx.serialization.Serializable

@Serializable
data object TitanGraphDestination

@Serializable
data object TitanTabDestination

/**
 * The inventory, pushed from the tab's Inventory link or a drop reveal's "See in inventory".
 *
 * @property item the gear or habitat whose sheet opens on arrival, or null for none.
 */
@Serializable
data class TitanInventoryDestination(val item: String? = null)

/** The roster, pushed from the stage's roster button: every titan the user keeps, and which one is active. */
@Serializable
data object TitanRosterDestination

/**
 * The Titan tab, as a top-level graph.
 *
 * @param onOpenInventory the supplies' Inventory link, or a reveal's "See in inventory" with the piece it dropped:
 *   opens [TitanInventoryDestination].
 * @param onOpenRoster the stage's roster button: opens [TitanRosterDestination].
 * @param onBack the inventory's and the roster's way back to the tab.
 */
fun NavGraphBuilder.titanGraph(
    onOpenInventory: (item: String?) -> Unit,
    onOpenRoster: () -> Unit,
    onBack: () -> Unit,
) {
    navigation<TitanGraphDestination>(startDestination = TitanTabDestination) {
        composable<TitanTabDestination> {
            TitanTabRoute(onOpenInventory = onOpenInventory, onOpenRoster = onOpenRoster)
        }
    }
    composable<TitanInventoryDestination> {
        InventoryRoute(onBack = onBack)
    }
    composable<TitanRosterDestination> {
        RosterRoute(onBack = onBack)
    }
}
