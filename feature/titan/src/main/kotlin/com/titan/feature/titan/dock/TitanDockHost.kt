package com.titan.feature.titan.dock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.ui.component.titan.TitanDock
import com.titan.core.ui.component.titan.titanName
import com.titan.core.ui.theme.LocalReducedMotion
import com.titan.feature.titan.R
import com.titan.feature.titan.tab.EvolutionDialog
import com.titan.feature.titan.tab.status

/**
 * The dock as the scaffold places it: the active titan, or nothing at all when there is none.
 *
 * The scaffold decides where it may appear; this decides whether there is a titan to show.
 *
 * @param onOpen opens the Titan tab.
 */
@Composable
fun TitanDockHost(
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: TitanDockViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    AnimatedTitanDock(state, onOpen, modifier)
    // A dialog, so it shows over whichever tab the dock is on; the Titan tab announces its own.
    (state as? TitanDockUiState.Shown)?.let { shown ->
        shown.evolution?.let { form ->
            EvolutionDialog(shown.name, shown.speciesId, form, shown.steadfast) { viewModel.onEvolutionSeen(form) }
        }
    }
}

/**
 * The dock for [state], rising out of the bottom bar when a titan appears and sinking back when
 * it goes.
 *
 * The view model starts [TitanDockUiState.Hidden] until the active titan is read, so on every cold
 * start the dock appears a moment after the tabs. It is part of the bar's slot, so the Scaffold
 * shrinks the tab above it as it grows: animated, the content slides up instead of jumping. With
 * [LocalReducedMotion] it appears and goes at once. A dock already shown when this enters
 * composition, as on leaving the Titan tab, is drawn straight away.
 */
@Composable
internal fun AnimatedTitanDock(
    state: TitanDockUiState,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shown = state as? TitanDockUiState.Shown
    // The last titan drawn, so the dock still has one to show while it sinks away.
    val last = remember { mutableStateOf(shown) }
    if (shown != null) last.value = shown
    val reducedMotion = LocalReducedMotion.current
    AnimatedVisibility(
        visible = shown != null,
        modifier = modifier,
        enter = if (reducedMotion) EnterTransition.None else expandVertically(expandFrom = Alignment.Top) + fadeIn(),
        exit = if (reducedMotion) ExitTransition.None else shrinkVertically(shrinkTowards = Alignment.Top) + fadeOut(),
    ) {
        last.value?.let { TitanDockContent(it, onOpen) }
    }
}

/** The dock for [state], with its words resolved. */
@Composable
fun TitanDockContent(
    state: TitanDockUiState.Shown,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val name = titanName(state.name, state.speciesId, state.form)
    val status = stringResource(state.activity.status())
    // One format string per shape rather than pieces joined in Kotlin: the order of the parts and
    // what goes between them belong to the locale.
    val spoken = if (state.hungry) {
        stringResource(R.string.titan_dock_hungry_description, name, status)
    } else {
        stringResource(R.string.titan_dock_description, name, status)
    }
    TitanDock(
        header = stringResource(R.string.titan_header, name, state.level),
        status = status,
        activity = state.activity,
        habitat = state.habitat,
        fuel = state.fuel,
        hungry = state.hungry,
        gear = state.gear,
        contentDescription = spoken,
        onClick = onOpen,
        modifier = modifier,
        form = state.form,
        steadfast = state.steadfast,
    )
}
