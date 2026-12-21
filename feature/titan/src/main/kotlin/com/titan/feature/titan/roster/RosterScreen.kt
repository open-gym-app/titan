package com.titan.feature.titan.roster

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanFuel
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.EmptyState
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.TitanDialog
import com.titan.core.ui.component.titan.TitanSprite
import com.titan.core.ui.component.titan.label
import com.titan.core.ui.component.titan.titanName
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.titan.R
import com.titan.core.ui.R as UiR

@Composable
fun RosterRoute(
    onBack: () -> Unit,
    viewModel: RosterViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    RosterScreen(state = state, onEvent = viewModel::onEvent, onBack = onBack)
}

/**
 * The roster: every titan the user keeps, each in its own form and gear, with its level, its
 * stage and branch, and its fuel. The active one is marked; tapping another makes it active.
 * Letting one go is the quiet button at the end of its row, and asks first.
 *
 * Pushed from the Titan tab, outside the tabs, so it draws its own bar.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RosterScreen(
    state: RosterUiState,
    onEvent: (RosterEvent) -> Unit,
    onBack: () -> Unit,
) {
    Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.fillMaxSize()) {
        Column {
            TopAppBar(
                title = { Text(stringResource(R.string.titan_roster)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = stringResource(R.string.titan_roster_back),
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.background),
            )
            when (state) {
                RosterUiState.Loading -> Unit

                is RosterUiState.Ready -> if (state.titans.isEmpty()) {
                    EmptyState(
                        title = stringResource(R.string.titan_roster_empty_title),
                        description = stringResource(R.string.titan_roster_empty_body),
                    )
                } else {
                    Roster(state, onEvent)
                }
            }
        }
    }
    (state as? RosterUiState.Ready)?.releasing?.let { titan ->
        RosterReleaseDialog(titan, onEvent)
    }
}

@Composable
private fun Roster(
    state: RosterUiState.Ready,
    onEvent: (RosterEvent) -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(
            horizontal = TitanTheme.spacing.screen,
            vertical = TitanTheme.spacing.section,
        ),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        modifier = Modifier.fillMaxSize(),
    ) {
        items(state.titans, key = { it.petId }) { titan ->
            RosterRow(
                titan,
                onSelect = { onEvent(RosterEvent.Select(titan.petId)) },
                onRelease = { onEvent(RosterEvent.StartRelease(titan.petId)) },
            )
        }
        item {
            Text(
                stringResource(if (state.titans.size == 1) R.string.titan_roster_one else R.string.titan_roster_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = TitanTheme.spacing.sm),
            )
        }
    }
}

/**
 * One titan: a row that is read whole, as one sentence, and pressed whole to make it active. The
 * release button beside it is its own node, named by the titan it lets go.
 */
@Composable
private fun RosterRow(
    titan: RosterTitan,
    onSelect: () -> Unit,
    onRelease: () -> Unit,
) {
    val name = titanName(titan.name, titan.speciesId, titan.form)
    val stage = titan.stageLabel()
    val detail = stringResource(R.string.titan_roster_detail, titan.level, stage)
    val figure = stringResource(UiR.string.titan_vital_value, titan.fuel, TitanFuel.MAX)
    val fuel = stringResource(
        UiR.string.badge_with_qualifier,
        stringResource(UiR.string.titan_vital_fuel),
        if (titan.hungry) {
            stringResource(UiR.string.badge_with_qualifier, stringResource(UiR.string.titan_vital_low), figure)
        } else {
            figure
        },
    )
    val spoken = stringResource(
        if (titan.active) R.string.titan_roster_active_description else R.string.titan_roster_titan_description,
        name,
        titan.level,
        stage,
        titan.fuel,
        TitanFuel.MAX,
    )
    val makeActive = stringResource(R.string.titan_roster_make_active)
    TitanCard(shape = MaterialTheme.shapes.small, accented = titan.active) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .weight(1f)
                    .clickable(
                        enabled = !titan.active,
                        onClickLabel = makeActive,
                        role = Role.Button,
                        onClick = onSelect,
                    )
                    .semantics(mergeDescendants = true) {
                        contentDescription = spoken
                        selected = titan.active
                    }
                    .padding(TitanTheme.spacing.card),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            ) {
                TitanSprite(
                    activity = TitanActivity.IDLE,
                    look = titan.look,
                    contentDescription = null,
                    still = true,
                    fit = true,
                    modifier = Modifier.size(ROSTER_SPRITE_SIZE.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
                    ) {
                        Text(
                            name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        if (titan.active) {
                            TitanBadge(stringResource(R.string.titan_roster_active), tone = BadgeTone.ACCENT)
                        }
                    }
                    Text(
                        detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        fuel,
                        style = TitanTheme.typography.numericSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onRelease, modifier = Modifier.padding(end = TitanTheme.spacing.sm)) {
                Icon(
                    Icons.Outlined.Delete,
                    contentDescription = stringResource(R.string.titan_release, name),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** The stage, with the branch after it once the titan has one: "Juvenile", "Adult · Flow". */
@Composable
private fun RosterTitan.stageLabel(): String =
    branch?.let { stringResource(UiR.string.badge_with_qualifier, stage.label(), it.label()) } ?: stage.label()

/**
 * Asks before [titan] goes for good. Its level and stage stand under its name, because two unnamed
 * titans of one species share that name.
 */
@Composable
private fun RosterReleaseDialog(
    titan: RosterTitan,
    onEvent: (RosterEvent) -> Unit,
) {
    val name = titanName(titan.name, titan.speciesId, titan.form)
    TitanDialog(
        onDismissRequest = { onEvent(RosterEvent.CancelRelease) },
        confirmButton = {
            TextButton(
                onClick = { onEvent(RosterEvent.ConfirmRelease) },
                colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
            ) { Text(stringResource(R.string.titan_release_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(RosterEvent.CancelRelease) }) {
                Text(stringResource(R.string.titan_release_cancel))
            }
        },
        title = { Text(stringResource(R.string.titan_release_title, name)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
                Text(
                    stringResource(R.string.titan_roster_detail, titan.level, titan.stageLabel()),
                    style = MaterialTheme.typography.titleSmall,
                )
                Text(stringResource(R.string.titan_release_body, name))
            }
        },
    )
}

private const val ROSTER_SPRITE_SIZE = 64
