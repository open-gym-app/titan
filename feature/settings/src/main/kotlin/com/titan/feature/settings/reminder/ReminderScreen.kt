package com.titan.feature.settings.reminder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceRow
import com.titan.core.ui.component.PreferenceSwitchRow
import com.titan.core.ui.component.TimePickerDialog
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.component.WeekdayPicker
import com.titan.core.ui.format.formatReminderDays
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R
import java.time.DayOfWeek
import java.time.LocalTime

/** The workout reminder: the switch, the days, and the time. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReminderScreen(
    state: ReminderUiState,
    onEvent: (ReminderEvent) -> Unit,
    onBack: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val saveFailed = stringResource(R.string.settings_save_failed)

    LaunchedEffect(state.saveFailed) {
        if (!state.saveFailed) return@LaunchedEffect
        onEvent(ReminderEvent.MessageShown)
        snackbarHostState.showSnackbar(saveFailed)
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { ReminderTopBar(onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            NextReminderHeader(state)

            PreferenceGroup(title = stringResource(R.string.reminder_group_reminder)) {
                PreferenceSwitchRow(
                    label = stringResource(R.string.reminder_enabled),
                    supporting = stringResource(R.string.reminder_enabled_detail),
                    checked = state.enabled,
                    onCheckedChange = { onEvent(ReminderEvent.Toggled(it)) },
                )

                if (state.enabled) {
                    PermissionRows(
                        permission = state.permission,
                        isExact = state.isExact,
                        onEvent = onEvent,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onOpenExactAlarmSettings = onOpenExactAlarmSettings,
                    )
                }
            }

            DaysGroup(state = state, onEvent = onEvent)

            PreferenceGroup(title = stringResource(R.string.reminder_group_time)) {
                PreferenceRow(
                    label = stringResource(R.string.reminder_time),
                    value = formatTimeOfDay(state.reminders.timeOfDay),
                    onClick = { onEvent(ReminderEvent.TimeRequested) },
                )
            }
        }
    }

    if (state.timePickerOpen) {
        TimePickerDialog(
            time = state.reminders.timeOfDay,
            title = stringResource(R.string.reminder_time),
            onConfirm = { onEvent(ReminderEvent.TimeSelected(it)) },
            onDismiss = { onEvent(ReminderEvent.TimeDismissed) },
        )
    }
}

/** The header: the time, big, and one line saying what is going to happen to it. */
@Composable
private fun NextReminderHeader(state: ReminderUiState) {
    TitanCard(
        modifier = Modifier.fillMaxWidth(),
        accented = state.hasNextOccurrence,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(TitanTheme.spacing.card),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Eyebrow(text = formatReminderDays(state.reminders.days))
            Text(
                text = formatTimeOfDay(state.reminders.timeOfDay),
                style = TitanTheme.typography.numericDisplay,
                color = if (state.hasNextOccurrence) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            )
            Text(
                text = state.statusLine(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

/** The one line under the time, in the order the reasons actually block each other. */
@Composable
private fun ReminderUiState.statusLine(): String =
    when {
        !enabled -> stringResource(R.string.reminder_status_off)
        !reminders.isSchedulable -> stringResource(R.string.reminder_status_no_days)
        !permission.isGranted -> stringResource(R.string.reminder_status_blocked)
        nextOccurrence != null -> stringResource(R.string.reminder_status_next, formatSessionDate(nextOccurrence))
        else -> stringResource(R.string.reminder_status_off)
    }

/** The days, with a note under them for the schedule that has none. */
@Composable
private fun DaysGroup(
    state: ReminderUiState,
    onEvent: (ReminderEvent) -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.reminder_group_days)) {
        Column(
            modifier = Modifier.padding(TitanTheme.spacing.card),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        ) {
            WeekdayPicker(
                selected = state.reminders.days,
                onToggle = { day, selected -> onEvent(ReminderEvent.DaySelected(day, selected)) },
            )
            if (!state.reminders.isSchedulable) {
                Text(
                    text = stringResource(R.string.reminder_days_empty_detail),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/** Whatever the platform has to say about a reminder that is switched on. */
@Composable
private fun PermissionRows(
    permission: NotificationPermissionState,
    isExact: Boolean,
    onEvent: (ReminderEvent) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenExactAlarmSettings: () -> Unit,
) {
    when (permission) {
        NotificationPermissionState.GRANTED -> Unit

        NotificationPermissionState.DENIED -> {
            HairlineDivider()
            PreferenceRow(
                label = stringResource(R.string.settings_notifications_blocked),
                supporting = stringResource(R.string.settings_notifications_blocked_detail),
                external = true,
                onClick = onOpenNotificationSettings,
            )
        }

        NotificationPermissionState.NOT_REQUESTED -> {
            HairlineDivider()
            PreferenceRow(
                label = stringResource(R.string.settings_notifications_allow),
                supporting = stringResource(R.string.settings_notifications_allow_detail),
                onClick = { onEvent(ReminderEvent.PermissionRequested) },
            )
        }
    }

    if (!isExact) {
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.reminder_inexact),
            supporting = stringResource(R.string.reminder_inexact_detail),
            external = true,
            onClick = onOpenExactAlarmSettings,
        )
    }
}

/** The screen's own bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReminderTopBar(onBack: () -> Unit) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_reminders),
                    style = MaterialTheme.typography.titleLarge,
                )
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.settings_back),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background,
                titleContentColor = MaterialTheme.colorScheme.onSurface,
                navigationIconContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
            ),
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
    }
}

// previews

/** Monday 27 April 2026 at 18:00 UTC. */
private const val NEXT_MONDAY_MILLIS = 1_777_312_800_000L

/** Tall enough to capture the whole screen; a preview clips at the device height otherwise. */
private const val FULL_SCREEN_HEIGHT_DP = 900

/** A reminder time other than the default. */
private val EARLY_MORNING = LocalTime.of(6, 30)

@Preview(name = "Reminder", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ReminderScreenPreview() {
    TitanTheme {
        ReminderScreen(
            state = ReminderUiState(
                enabled = true,
                nextOccurrence = NEXT_MONDAY_MILLIS,
            ),
            onEvent = {},
            onBack = {},
            onOpenNotificationSettings = {},
            onOpenExactAlarmSettings = {},
        )
    }
}

/** Every label at twice its size. */
@Preview(
    name = "Reminder - twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun ReminderScreenLargeFontPreview() {
    TitanTheme {
        ReminderScreen(
            state = ReminderUiState(
                enabled = true,
                nextOccurrence = NEXT_MONDAY_MILLIS,
            ),
            onEvent = {},
            onBack = {},
            onOpenNotificationSettings = {},
            onOpenExactAlarmSettings = {},
        )
    }
}

@Preview(name = "Reminder - off, dark", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ReminderScreenOffPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        ReminderScreen(
            state = ReminderUiState(
                enabled = false,
                reminders = ReminderPreferences(
                    days = setOf(DayOfWeek.TUESDAY, DayOfWeek.THURSDAY, DayOfWeek.SATURDAY),
                    timeOfDay = EARLY_MORNING,
                ),
            ),
            onEvent = {},
            onBack = {},
            onOpenNotificationSettings = {},
            onOpenExactAlarmSettings = {},
        )
    }
}

/** Blocked, and carrying an occurrence. */
@Preview(name = "Reminder - blocked and inexact", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ReminderScreenBlockedPreview() {
    TitanTheme {
        ReminderScreen(
            state = ReminderUiState(
                enabled = true,
                nextOccurrence = NEXT_MONDAY_MILLIS,
                permission = NotificationPermissionState.DENIED,
                isExact = false,
            ),
            onEvent = {},
            onBack = {},
            onOpenNotificationSettings = {},
            onOpenExactAlarmSettings = {},
        )
    }
}

@Preview(name = "Reminder - no days", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun ReminderScreenNoDaysPreview() {
    TitanTheme {
        ReminderScreen(
            state = ReminderUiState(
                enabled = true,
                reminders = ReminderPreferences(days = emptySet()),
            ),
            onEvent = {},
            onBack = {},
            onOpenNotificationSettings = {},
            onOpenExactAlarmSettings = {},
        )
    }
}
