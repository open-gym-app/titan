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
 * Outside the tab's graph, like the quest log: it draws its own bar with the way back, and the tab
 * bar above it would be a second title.
 *
 * @property item the gear or habitat whose sheet opens on arrival, or null for none.
 */
@Serializable
data class TitanInventoryDestination(val item: String? = null)

/**
 * The roster, pushed from the stage's roster button: every titan the user keeps, and which one is
 * active. Outside the tab's graph, like the inventory, for the same reason.
 */
@Serializable
data object TitanRosterDestination

/**
 * The Titan tab, as a top-level graph.
 *
 * @param onOpenInventory the supplies' Inventory link, or a reveal's "See in inventory" with the
 *   piece it dropped: opens [TitanInventoryDestination].
 * @param onOpenRoster the stage's roster button: opens [TitanRosterDestination].
 * @param onBack the inventory's and the roster's way back to the tab.
 */
fun NavGraphBuilder.titanGraph(
    onOpenInventory: (item: String?) -> Unit,
    onOpenRoster: () -> Unit,
    onBack: () -> Unit,
) {
    navigation<TitanGraphDestination>(startDestination = TitanTabDestination) {
        // No `deepLinks` here: `DeepLinks.TITANS` names a tab, and the app opens it the way a tap
        // on the tab does (`TitanAppState.openDeepLink`). Registered as a deep link, it would be
        // navigated into, and the tab bar's save-and-restore would then send Home back here.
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
