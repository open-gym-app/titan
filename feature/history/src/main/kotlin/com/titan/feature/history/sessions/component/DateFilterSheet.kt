package com.titan.feature.history.sessions.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.component.SheetDragHandle
import com.titan.core.ui.component.TitanFilterChip
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R
import com.titan.feature.history.sessions.DateFilter
import java.time.Instant
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneOffset

/** The window of time the history is narrowed to, in a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateFilterSheet(
    filter: DateFilter,
    onFilterSelected: (DateFilter) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { SheetDragHandle() },
    ) {
        DateFilterPanel(
            filter = filter,
            onFilterSelected = onFilterSelected,
            onDone = onDismiss,
        )
    }
}

/** The presets, the picker, and the way out. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun DateFilterPanel(
    filter: DateFilter,
    onFilterSelected: (DateFilter) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var picking by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = TitanTheme.spacing.screen)
            .padding(bottom = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        Text(
            text = stringResource(R.string.sessions_dates),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        ) {
            TitanFilterChip(
                label = stringResource(R.string.sessions_dates_all),
                selected = filter == DateFilter.All,
                onClick = { onFilterSelected(DateFilter.All) },
            )
            PRESET_WINDOWS.forEach { days ->
                TitanFilterChip(
                    label = pluralStringResource(R.plurals.sessions_dates_last_days, days, days),
                    selected = filter == DateFilter.LastDays(days),
                    onClick = { onFilterSelected(DateFilter.LastDays(days)) },
                )
            }
            TitanFilterChip(
                label = (filter as? DateFilter.Between)?.label()
                    ?: stringResource(R.string.sessions_dates_custom),
                selected = filter is DateFilter.Between,
                onClick = { picking = true },
            )
        }

        Button(
            onClick = onDone,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = stringResource(R.string.sessions_dates_done),
                style = MaterialTheme.typography.labelLarge,
            )
        }
    }

    if (picking) {
        DateRangeDialog(
            initial = filter as? DateFilter.Between,
            onConfirm = {
                onFilterSelected(it)
                picking = false
            },
            onDismiss = { picking = false },
        )
    }
}

/** Material's own range picker, in a dialog. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateRangeDialog(
    initial: DateFilter.Between?,
    onConfirm: (DateFilter.Between) -> Unit,
    onDismiss: () -> Unit,
) {
    val pickerState = rememberDateRangePickerState(
        initialSelectedStartDateMillis = initial?.start?.toUtcMillis(),
        initialSelectedEndDateMillis = initial?.end?.toUtcMillis(),
    )
    val start = pickerState.selectedStartDateMillis
    val end = pickerState.selectedEndDateMillis

    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    if (start != null) {
                        onConfirm(
                            DateFilter.Between(
                                start = start.toUtcDate(),
                                end = (end ?: start).toUtcDate(),
                            ),
                        )
                    }
                },
                enabled = start != null,
            ) {
                Text(text = stringResource(R.string.sessions_dates_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.sessions_dates_cancel))
            }
        },
    ) {
        DateRangePicker(state = pickerState)
    }
}

/** `Mon 28 Apr 2026 – Sun 3 May 2026`, or just the one day when both ends match. */
@Composable
private fun DateFilter.Between.label(): String =
    if (start == end) {
        formatSessionDate(start)
    } else {
        stringResource(R.string.sessions_dates_range, formatSessionDate(start), formatSessionDate(end))
    }

private fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

private fun Long.toUtcDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** The windows offered as chips, in days. */
private val PRESET_WINDOWS = listOf(7, 30, 90)

// Previews

/** A whole month, picked by hand. */
private val PREVIEW_RANGE = DateFilter.Between(
    start = YearMonth.of(2026, 4).atDay(1),
    end = YearMonth.of(2026, 4).atEndOfMonth(),
)

@Preview(name = "Date filter", showBackground = true)
@Composable
fun DateFilterPanelPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        DateFilterPanel(filter = DateFilter.All, onFilterSelected = {}, onDone = {})
    }
}

@Preview(name = "Date filter - a window set", showBackground = true)
@Composable
fun DateFilterPanelSelectedPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        DateFilterPanel(
            filter = PREVIEW_RANGE,
            onFilterSelected = {},
            onDone = {},
        )
    }
}
