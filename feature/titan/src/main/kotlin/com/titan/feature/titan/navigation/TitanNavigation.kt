package com.titan.feature.titan.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.compose.navigation
import com.titan.feature.titan.inventory.InventoryRoute
import com.titan.feature.titan.tab.TitanTabRoute
import kotlinx.serialization.Serializable

@Serializable
data object TitanGraphDestination

@Serializable
data object TitanTabDestination

/**
 * The inventory, pushed from the tab's Inventory link. Outside the tab's graph, like the quest
 * log: it draws its own bar with the way back, and the tab bar above it would be a second title.
 */
@Serializable
data object TitanInventoryDestination

/**
 * The Titan tab, as a top-level graph.
 *
 * @param onOpenInventory the supplies' Inventory link: opens [TitanInventoryDestination].
 * @param onOpenSpar the Spar option, which opens the spar screen rather than starting a bout (#299).
 * @param onBack the inventory's way back to the tab.
 */
fun NavGraphBuilder.titanGraph(
    onOpenInventory: () -> Unit,
    onOpenSpar: () -> Unit,
    onBack: () -> Unit,
) {
    navigation<TitanGraphDestination>(startDestination = TitanTabDestination) {
        // No `deepLinks` here: `DeepLinks.TITANS` names a tab, and the app opens it the way a tap
        // on the tab does (`TitanAppState.openDeepLink`). Registered as a deep link, it would be
        // navigated into, and the tab bar's save-and-restore would then send Home back here.
        composable<TitanTabDestination> {
            TitanTabRoute(onOpenInventory = onOpenInventory, onOpenSpar = onOpenSpar)
        }
    }
    composable<TitanInventoryDestination> {
        InventoryRoute(onBack = onBack)
    }
}
