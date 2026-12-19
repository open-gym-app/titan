package com.titan.app.navigation

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.titan.feature.session.navigation.SessionGraphDestination

/** What the shell needs to know about where the user is, and the one way it moves them between tabs. */
@Stable
class TitanAppState(val navController: NavHostController) {

    /** The chrome for wherever the user currently is. */
    val chrome: ShellChrome
        @Composable get() = ShellChrome.of(
            navController.currentBackStackEntryAsState().value?.destination,
        )

    /**
     * Opens [uri]: a tab's own link by switching to that tab, any other link over the tabs with
     * [NavHostController.openDeepLink].
     */
    fun openDeepLink(uri: Uri) {
        val tab = TopLevelDestination.entries.firstOrNull { it.deepLink != null && it.deepLink == uri.toString() }
        if (tab != null) navigateToTopLevelDestination(tab) else navController.openDeepLink(uri)
    }

    /** Switch tabs, preserving what each one had on its stack. */
    fun navigateToTopLevelDestination(topLevelDestination: TopLevelDestination) {
        val current = ShellChrome.of(navController.currentBackStackEntry?.destination)
        if (current.currentTopLevelDestination == topLevelDestination) return

        navController.navigate(topLevelDestination.graphDestination) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            restoreState = true
            launchSingleTop = true
        }
    }
}

/** The questions the shell asks of a destination, answered together from one back-stack read. */
@Immutable
data class ShellChrome(
    /** The tab the user is in, or `null` outside the tab scaffold. */
    val currentTopLevelDestination: TopLevelDestination?,
    /** The session flow takes the whole screen. */
    val isInSessionFlow: Boolean,
) {
    val shouldShowBottomBar: Boolean = currentTopLevelDestination != null && !isInSessionFlow

    companion object {
        fun of(destination: NavDestination?): ShellChrome =
            ShellChrome(
                currentTopLevelDestination = destination?.let { current ->
                    TopLevelDestination.entries.firstOrNull { topLevel ->
                        current.hierarchy.any { it.hasRoute(topLevel.graphRoute) }
                    }
                },
                isInSessionFlow = destination?.hierarchy
                    ?.any { it.hasRoute(SessionGraphDestination::class) } == true,
            )
    }
}

@Composable
fun rememberTitanAppState(navController: NavHostController = rememberNavController()): TitanAppState =
    remember(navController) { TitanAppState(navController) }
