package com.titan.feature.settings.healthconnect.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import com.titan.core.domain.healthconnect.HealthConnectBackfillCount
import com.titan.core.domain.healthconnect.HealthConnectBackfillRange
import com.titan.core.domain.healthconnect.HealthConnectBackfillRun
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceRow
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R
import com.titan.feature.settings.component.ChoiceRow
import com.titan.feature.settings.component.SettingsChoice
import com.titan.feature.settings.healthconnect.HealthConnectBackfillDialog
import com.titan.feature.settings.healthconnect.HealthConnectEvent
import com.titan.feature.settings.healthconnect.HealthConnectUiState

/**
 * Sharing what was logged before connecting: one row that opens the dialog, or, while a run is
 * going, how far it has got and the way to stop it.
 *
 * A group of its own rather than a row in [WorkoutsGroup]: it sends weigh-ins as well as workouts,
 * and it is the one thing on the screen that keeps going after the user leaves it.
 */
@Composable
internal fun HistoryGroup(
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.health_connect_group_history)) {
        when (val run = state.backfill) {
            is HealthConnectBackfillRun.Running -> {
                BackfillProgress(run = run)
                HairlineDivider()
                PreferenceRow(
                    label = stringResource(R.string.health_connect_backfill_stop),
                    supporting = stringResource(R.string.health_connect_backfill_stop_detail),
                    destructive = true,
                    onClick = { onEvent(HealthConnectEvent.BackfillStopRequested) },
                )
            }

            else -> PreferenceRow(
                label = stringResource(R.string.health_connect_backfill),
                supporting = backfillDetail(state.canShareHistory, run),
                enabled = state.canShareHistory,
                onClick = { onEvent(HealthConnectEvent.BackfillRequested) },
            )
        }
    }
}

/** What the row says under its label: what it does, or how the last run ended. */
@Composable
private fun backfillDetail(
    canShare: Boolean,
    run: HealthConnectBackfillRun,
): String =
    when {
        !canShare -> stringResource(R.string.health_connect_backfill_blocked_detail)

        run is HealthConnectBackfillRun.Completed ->
            pluralStringResource(R.plurals.health_connect_backfill_done_detail, run.shared, run.shared)

        run == HealthConnectBackfillRun.Failed -> stringResource(R.string.health_connect_backfill_failed_detail)

        run == HealthConnectBackfillRun.Cancelled -> stringResource(R.string.health_connect_backfill_cancelled_detail)

        else -> stringResource(R.string.health_connect_backfill_detail)
    }

/**
 * How far a run has got, drawn and spoken as one line: a progress bar a screen reader skips is
 * a run the user cannot follow. Polite, so a batch landing does not cut off what is being read.
 * Indeterminate until the run has counted its rows — waiting rather than counting when Health
 * Connect held the count back — and the count is clamped: rows logged or deleted since it began
 * can leave [HealthConnectBackfillRun.Running.done] past its total.
 */
@Composable
private fun BackfillProgress(run: HealthConnectBackfillRun.Running) {
    val done = run.done.coerceAtMost(run.total)
    val label = when {
        run.total == 0 && run.waiting -> stringResource(R.string.health_connect_backfill_waiting_to_start)
        run.total == 0 -> stringResource(R.string.health_connect_backfill_starting)
        run.waiting -> stringResource(R.string.health_connect_backfill_waiting, done, run.total)
        else -> stringResource(R.string.health_connect_backfill_progress, done, run.total)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TOUCH_TARGET)
            .padding(horizontal = TitanTheme.spacing.xl, vertical = TitanTheme.spacing.lg)
            .clearAndSetSemantics {
                contentDescription = label
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        Text(
            text = stringResource(R.string.health_connect_backfill_running),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (run.total > 0) {
            LinearProgressIndicator(
                progress = { done.toFloat() / run.total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The dialog before sharing: the three ranges, each with what it would send, the choice about
 * workouts imported from files, and "Share" — offered only once the counts are in and the chosen
 * range holds something, so nothing is ever sent without its number having been on screen.
 *
 * The file imports are left out unless ticked, with the reason beside the box: the app they came
 * from may have written them to Health Connect already, and Health Connect cannot tell its record
 * and Titan's apart. The box is only drawn when the chosen range holds any.
 */
@Composable
internal fun BackfillDialog(
    state: HealthConnectUiState,
    dialog: HealthConnectBackfillDialog,
    onEvent: (HealthConnectEvent) -> Unit,
) {
    val counts = dialog.counts
    val selected = counts?.get(dialog.range)?.let(state::shareable)
    AlertDialog(
        onDismissRequest = { onEvent(HealthConnectEvent.BackfillDismissed) },
        title = { Text(text = stringResource(R.string.health_connect_backfill_dialog_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
            ) {
                Text(text = stringResource(R.string.health_connect_backfill_dialog_intro))
                Column(modifier = Modifier.selectableGroup()) {
                    HealthConnectBackfillRange.entries.forEach { range ->
                        ChoiceRow(
                            choice = SettingsChoice(
                                value = range,
                                label = stringResource(range.label()),
                                detail = counts?.get(range)?.let { countText(state.shareable(it), dialog) }
                                    ?: stringResource(R.string.health_connect_backfill_counting),
                            ),
                            isSelected = range == dialog.range,
                            onSelect = { onEvent(HealthConnectEvent.BackfillRangeSelected(range)) },
                        )
                    }
                }
                if (selected != null && selected.workoutsFromFiles > 0) {
                    FileImportsRow(
                        count = selected.workoutsFromFiles,
                        checked = dialog.includeFileImports,
                        onCheckedChange = { onEvent(HealthConnectEvent.BackfillFileImportsToggled(it)) },
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onEvent(HealthConnectEvent.BackfillConfirmed) },
                enabled = dialog.selectedTotal(state::shareable) > 0,
            ) {
                Text(text = stringResource(R.string.health_connect_backfill_share))
            }
        },
        dismissButton = {
            TextButton(onClick = { onEvent(HealthConnectEvent.BackfillDismissed) }) {
                Text(text = stringResource(R.string.settings_dialog_cancel))
            }
        },
    )
}

/**
 * The file imports' box, the whole row one [Role.Checkbox] target, as [ChoiceRow] is one radio:
 * a box with its own handler would be a second, smaller control announcing the same thing.
 */
@Composable
private fun FileImportsRow(
    count: Int,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = MIN_TOUCH_TARGET)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = TitanTheme.spacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Checkbox(checked = checked, onCheckedChange = null)
        Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
            Text(
                text = stringResource(R.string.health_connect_backfill_file_imports),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = pluralStringResource(R.plurals.health_connect_backfill_file_imports_detail, count, count),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * What one range would send: its workouts — with the file imports when they are ticked — and its
 * weigh-ins, leaving out a kind the grant does not let through, or "nothing to share".
 */
@Composable
private fun countText(
    count: HealthConnectBackfillCount,
    dialog: HealthConnectBackfillDialog,
): String {
    val workouts = count.workouts + if (dialog.includeFileImports) count.workoutsFromFiles else 0
    val parts = listOfNotNull(
        workouts.takeIf { it > 0 }?.let { pluralStringResource(R.plurals.health_connect_backfill_workouts, it, it) },
        count.measurements.takeIf { it > 0 }?.let {
            pluralStringResource(R.plurals.health_connect_backfill_measurements, it, it)
        },
    )
    return when (parts.size) {
        0 -> stringResource(R.string.health_connect_backfill_nothing)
        1 -> parts.single()
        else -> stringResource(R.string.health_connect_backfill_count, parts[0], parts[1])
    }
}

private fun HealthConnectBackfillRange.label(): Int =
    when (this) {
        HealthConnectBackfillRange.LAST_30_DAYS -> R.string.health_connect_backfill_range_30_days
        HealthConnectBackfillRange.LAST_YEAR -> R.string.health_connect_backfill_range_year
        HealthConnectBackfillRange.EVERYTHING -> R.string.health_connect_backfill_range_everything
    }
