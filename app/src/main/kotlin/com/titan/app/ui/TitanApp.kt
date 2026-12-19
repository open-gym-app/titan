package com.titan.app.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import com.titan.app.R
import com.titan.app.navigation.TitanAppState
import com.titan.app.navigation.TitanNavHost
import com.titan.app.navigation.TopLevelDestination
import com.titan.app.navigation.rememberTitanAppState
import com.titan.feature.settings.navigation.SettingsDestination
import com.titan.feature.titan.dock.TitanDockHost

/**
 * The app shell: the chrome around the navigation graph.
 *
 * @param startsOnOnboarding where this launch opens — see `MainUiState.Ready`.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun TitanApp(
    startsOnOnboarding: Boolean,
    modifier: Modifier = Modifier,
    appState: TitanAppState = rememberTitanAppState(),
) {
    val chrome = appState.chrome

    Scaffold(
        modifier = modifier
            .fillMaxSize()
            .semantics { testTagsAsResourceId = true },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            chrome.currentTopLevelDestination
                ?.takeIf { chrome.shouldShowBottomBar }
                ?.let { destination ->
                    TitanTopBar(
                        destination = destination,
                        onSettingsClick = {
                            appState.navController.navigate(SettingsDestination) {
                                launchSingleTop = true
                            }
                        },
                    )
                }
        },
        bottomBar = {
            if (chrome.shouldShowBottomBar) {
                Column {
                    if (chrome.currentTopLevelDestination != TopLevelDestination.TITAN) {
                        TitanDockHost(onOpen = { appState.navigateToTopLevelDestination(TopLevelDestination.TITAN) })
                    }
                    TitanBottomBar(
                        destinations = TopLevelDestination.entries,
                        currentDestination = chrome.currentTopLevelDestination,
                        onNavigate = appState::navigateToTopLevelDestination,
                    )
                }
            }
        },
    ) { innerPadding ->
        TitanNavHost(
            appState = appState,
            startsOnOnboarding = startsOnOnboarding,
            modifier = Modifier
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding),
        )
    }
}

/** The tab scaffold's top bar: the tab's name, and the way into settings. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TitanTopBar(
    destination: TopLevelDestination,
    onSettingsClick: () -> Unit,
) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(destination.labelRes),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            actions = {
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.action_settings),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                actionIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}
