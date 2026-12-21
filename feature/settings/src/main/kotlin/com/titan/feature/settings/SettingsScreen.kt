package com.titan.feature.settings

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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.ui.component.BadgeTone
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceInfoRow
import com.titan.core.ui.component.PreferenceRow
import com.titan.core.ui.component.PreferenceSoonRow
import com.titan.core.ui.component.PreferenceSwitchRow
import com.titan.core.ui.component.detail
import com.titan.core.ui.component.detailOrNull
import com.titan.core.ui.component.label
import com.titan.core.ui.format.formatAsClock
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatReminderSchedule
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.component.BarWeightDialog
import com.titan.feature.settings.component.ChoiceDialog
import com.titan.feature.settings.component.DeleteAllDataDialog
import com.titan.feature.settings.component.NotificationPermissionEffects
import com.titan.feature.settings.component.RestoreTemplatesDialog
import com.titan.feature.settings.component.SettingsChoice
import com.titan.feature.settings.component.TrainingGoalDialog
import com.titan.feature.settings.component.startAppNotificationSettings
import kotlinx.coroutines.flow.filterNotNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** Where the source lives. */
private const val GITHUB_URL = "https://github.com/open-gym-app/titan"

/** The rest durations the picker offers. */
private val REST_DURATIONS: List<Duration> =
    listOf(30, 45, 60, 90, 120, 150, 180, 240, 300).map { it.seconds }

/**
 * Settings, wired to its ViewModel.
 *
 * @param appVersion the running build's version name.
 */
@Composable
fun SettingsRoute(
    appVersion: String,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val context = LocalContext.current

    NotificationPermissionEffects(
        request = state.notificationPermissionRequest,
        onRequestShown = { viewModel.onEvent(SettingsEvent.Notification.PermissionRequestShown) },
        onRecheck = { viewModel.onEvent(SettingsEvent.Notification.PermissionRechecked) },
    )

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(SettingsEvent.HealthConnectRechecked) }

    SettingsScreen(
        state = state,
        appVersion = appVersion,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenBackup = onOpenBackup,
        onOpenImport = onOpenImport,
        onOpenLink = uriHandler::openUri,
        onOpenNotificationSettings = { context.startAppNotificationSettings() },
        onOpenReminders = onOpenReminders,
        onOpenLicences = onOpenLicences,
        onOpenHealthConnect = onOpenHealthConnect,
        modifier = modifier,
    )
}

/** Every setting the app has, and a row for every one it is going to have. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    appVersion: String,
    onEvent: (SettingsEvent) -> Unit,
    onBack: () -> Unit,
    onOpenBackup: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenLink: (String) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenReminders: () -> Unit,
    onOpenLicences: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message?.text()

    val currentMessage by rememberUpdatedState(message)
    LaunchedEffect(Unit) {
        snapshotFlow { currentMessage }
            .filterNotNull()
            .collect { text ->
                onEvent(SettingsEvent.MessageShown)
                snackbarHostState.showSnackbar(text)
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { SettingsTopBar(onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            AppearanceGroup(state.preferences, onEvent)
            WorkoutGroup(state.preferences, state.missingDefaultTemplates, onEvent)
            DataGroup(
                healthConnectOffered = state.healthConnectOffered,
                onEvent = onEvent,
                onOpenBackup = onOpenBackup,
                onOpenImport = onOpenImport,
                onOpenHealthConnect = onOpenHealthConnect,
            )
            NotificationsGroup(
                preferences = state.preferences,
                permission = state.notificationPermission,
                onEvent = onEvent,
                onOpenNotificationSettings = onOpenNotificationSettings,
                onOpenReminders = onOpenReminders,
            )
            AboutGroup(appVersion = appVersion, onOpenLink = onOpenLink, onOpenLicences = onOpenLicences)
            Footer()
        }
    }

    SettingsDialogs(state = state, onEvent = onEvent)
}

@Composable
private fun AppearanceGroup(
    preferences: UserPreferences,
    onEvent: (SettingsEvent) -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.settings_group_appearance)) {
        PreferenceRow(
            label = stringResource(R.string.settings_theme),
            value = preferences.theme.label(),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.THEME)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_units),
            value = preferences.unitSystem.label(),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.UNITS)) },
        )
        HairlineDivider()
        PreferenceInfoRow(
            label = stringResource(R.string.settings_font_scale),
            value = stringResource(R.string.settings_font_scale_value),
            supporting = stringResource(R.string.settings_font_scale_detail),
        )
    }
}

@Composable
private fun WorkoutGroup(
    preferences: UserPreferences,
    missingDefaultTemplates: List<String>,
    onEvent: (SettingsEvent) -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.settings_group_workout)) {
        PreferenceRow(
            label = stringResource(R.string.settings_rest_timer),
            value = preferences.defaultRestDuration.formatAsClock(),
            supporting = stringResource(R.string.settings_rest_timer_detail),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.REST_DURATION)) },
        )
        HairlineDivider()
        PreferenceSwitchRow(
            label = stringResource(R.string.settings_auto_open_rest_timer),
            supporting = stringResource(R.string.settings_auto_open_rest_timer_detail),
            checked = preferences.autoOpenRestTimer,
            onCheckedChange = { onEvent(SettingsEvent.AutoOpenRestTimerToggled(it)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_bar_weight),
            value = formatWeight(preferences.barWeight, preferences.unitSystem),
            supporting = stringResource(R.string.settings_bar_weight_detail),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.BAR_WEIGHT)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_training_goal),
            value = preferences.trainingGoal.label(),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.TRAINING_GOAL)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_fitness_level),
            value = preferences.fitnessLevel.label(),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.FITNESS_LEVEL)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_one_rep_max_formula),
            value = preferences.oneRepMaxFormula.label(),
            supporting = stringResource(R.string.settings_one_rep_max_formula_detail),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.ONE_REP_MAX_FORMULA)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_weekly_goal),
            value = formatCount(preferences.weeklyWorkoutGoal),
            supporting = stringResource(R.string.settings_weekly_goal_detail),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.WEEKLY_GOAL)) },
        )
        HairlineDivider()
        PreferenceSwitchRow(
            label = stringResource(R.string.settings_warmup_suggestions),
            supporting = stringResource(R.string.settings_warmup_suggestions_detail),
            checked = preferences.warmupSuggestions,
            onCheckedChange = { onEvent(SettingsEvent.WarmupSuggestionsToggled(it)) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_restore_templates),
            supporting = if (missingDefaultTemplates.isEmpty()) {
                stringResource(R.string.settings_restore_templates_none_missing)
            } else {
                pluralStringResource(
                    R.plurals.settings_restore_templates_detail,
                    missingDefaultTemplates.size,
                    missingDefaultTemplates.size,
                )
            },
            enabled = missingDefaultTemplates.isNotEmpty(),
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.RESTORE_TEMPLATES)) },
        )
    }
}

@Composable
private fun DataGroup(
    healthConnectOffered: Boolean,
    onEvent: (SettingsEvent) -> Unit,
    onOpenBackup: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenHealthConnect: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.settings_group_data)) {
        PreferenceRow(
            label = stringResource(R.string.settings_backup),
            supporting = stringResource(R.string.settings_backup_detail),
            onClick = onOpenBackup,
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_import),
            supporting = stringResource(R.string.settings_import_detail),
            onClick = onOpenImport,
        )
        HairlineDivider()
        if (healthConnectOffered) {
            PreferenceRow(
                label = stringResource(R.string.settings_health_connect),
                supporting = stringResource(R.string.settings_health_connect_detail),
                onClick = onOpenHealthConnect,
            )
            HairlineDivider()
        }
        PreferenceRow(
            label = stringResource(R.string.settings_delete_all),
            supporting = stringResource(R.string.settings_delete_all_detail),
            destructive = true,
            onClick = { onEvent(SettingsEvent.DialogRequested(SettingsDialog.DELETE_ALL)) },
        )
    }
}

/** The four notification switches, and whatever the system has to say about them. */
@Composable
private fun NotificationsGroup(
    preferences: UserPreferences,
    permission: NotificationPermissionState,
    onEvent: (SettingsEvent) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenReminders: () -> Unit,
) {
    val notifications = preferences.notifications

    PreferenceGroup(title = stringResource(R.string.settings_group_notifications)) {
        when (permission) {
            NotificationPermissionState.GRANTED -> Unit

            NotificationPermissionState.DENIED -> {
                PreferenceRow(
                    label = stringResource(R.string.settings_notifications_blocked),
                    supporting = stringResource(R.string.settings_notifications_blocked_detail),
                    external = true,
                    onClick = onOpenNotificationSettings,
                )
                HairlineDivider()
            }

            NotificationPermissionState.NOT_REQUESTED -> {
                PreferenceRow(
                    label = stringResource(R.string.settings_notifications_allow),
                    supporting = stringResource(R.string.settings_notifications_allow_detail),
                    onClick = { onEvent(SettingsEvent.Notification.PermissionRequested) },
                )
                HairlineDivider()
            }
        }

        PreferenceRow(
            label = stringResource(NotificationKind.REMINDERS.labelRes()),
            value = when {
                NotificationKind.REMINDERS in notifications -> formatReminderSchedule(preferences.reminders)
                else -> stringResource(R.string.settings_reminders_off)
            },
            supporting = stringResource(NotificationKind.REMINDERS.detailRes()),
            onClick = onOpenReminders,
        )
        HairlineDivider()

        NotificationKind.entries.filterNot { it == NotificationKind.REMINDERS }.forEach { kind ->
            PreferenceSwitchRow(
                label = stringResource(kind.labelRes()),
                supporting = stringResource(kind.detailRes()),
                checked = kind in notifications,
                badge = stringResource(R.string.settings_notifications_badge_blocked)
                    .takeIf { kind in notifications && permission == NotificationPermissionState.DENIED },
                badgeTone = BadgeTone.CRITICAL,
                onCheckedChange = { onEvent(SettingsEvent.Notification.Toggled(kind, it)) },
            )
            HairlineDivider()
        }

        PreferenceSoonRow(label = stringResource(R.string.settings_marketplace))
    }
}

@Composable
private fun AboutGroup(
    appVersion: String,
    onOpenLink: (String) -> Unit,
    onOpenLicences: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.settings_group_about)) {
        PreferenceInfoRow(label = stringResource(R.string.settings_version), value = appVersion)
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_github),
            supporting = stringResource(R.string.settings_github_detail),
            external = true,
            onClick = { onOpenLink(GITHUB_URL) },
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.settings_licences),
            supporting = stringResource(R.string.settings_licences_detail),
            onClick = onOpenLicences,
        )
        HairlineDivider()
        PreferenceSoonRow(label = stringResource(R.string.settings_donate))
    }
}

/** The closing line: what this app does not do. */
@Composable
private fun Footer() {
    Text(
        text = stringResource(R.string.settings_footer),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun SettingsDialogs(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
) {
    val dismiss = { onEvent(SettingsEvent.DialogDismissed) }

    when (state.dialog) {
        null -> Unit

        SettingsDialog.THEME -> ChoiceDialog(
            title = stringResource(R.string.settings_theme),
            choices = ThemePreference.entries.map { theme ->
                SettingsChoice(
                    value = theme,
                    label = theme.label(),
                    detail = theme.detailOrNull(),
                )
            },
            selected = state.preferences.theme,
            onSelect = { onEvent(SettingsEvent.ThemeSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.UNITS -> ChoiceDialog(
            title = stringResource(R.string.settings_units),
            choices = UnitSystem.entries.map { units ->
                SettingsChoice(
                    value = units,
                    label = units.label(),
                    detail = units.detail(),
                )
            },
            selected = state.preferences.unitSystem,
            onSelect = { onEvent(SettingsEvent.UnitSystemSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.REST_DURATION -> ChoiceDialog(
            title = stringResource(R.string.settings_rest_timer),
            choices = REST_DURATIONS.map { SettingsChoice(it, it.formatAsClock()) },
            selected = state.preferences.defaultRestDuration,
            onSelect = { onEvent(SettingsEvent.RestDurationSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.BAR_WEIGHT -> BarWeightDialog(
            barWeight = state.preferences.barWeight,
            unitSystem = state.preferences.unitSystem,
            onConfirm = { onEvent(SettingsEvent.BarWeightSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.TRAINING_GOAL -> TrainingGoalDialog(
            goal = state.preferences.trainingGoal,
            customRepRange = state.preferences.customRepRange,
            customIncrement = state.preferences.customIncrement
                ?: state.preferences.plates.loadStep
                ?: checkNotNull(PlateInventory.defaultFor(state.preferences.unitSystem).loadStep),
            unitSystem = state.preferences.unitSystem,
            onConfirm = { goal, range, increment ->
                onEvent(SettingsEvent.TrainingGoalSelected(goal, customRepRange = range, customIncrement = increment))
            },
            onDismiss = dismiss,
        )

        SettingsDialog.FITNESS_LEVEL -> ChoiceDialog(
            title = stringResource(R.string.settings_fitness_level),
            choices = FitnessLevel.entries.map { level ->
                SettingsChoice(
                    value = level,
                    label = level.label(),
                    detail = level.detail(),
                )
            },
            selected = state.preferences.fitnessLevel,
            onSelect = { onEvent(SettingsEvent.FitnessLevelSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.ONE_REP_MAX_FORMULA -> ChoiceDialog(
            title = stringResource(R.string.settings_one_rep_max_formula),
            choices = OneRepMaxFormula.entries.map { formula ->
                SettingsChoice(
                    value = formula,
                    label = formula.label(),
                    detail = formula.detail(),
                )
            },
            selected = state.preferences.oneRepMaxFormula,
            onSelect = { onEvent(SettingsEvent.OneRepMaxFormulaSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.WEEKLY_GOAL -> ChoiceDialog(
            title = stringResource(R.string.settings_weekly_goal),
            choices = StreakCalculator.WEEKLY_GOAL_RANGE.map { goal ->
                SettingsChoice(
                    value = goal,
                    label = pluralStringResource(R.plurals.settings_weekly_goal_value, goal, goal),
                )
            },
            selected = state.preferences.weeklyWorkoutGoal,
            onSelect = { onEvent(SettingsEvent.WeeklyGoalSelected(it)) },
            onDismiss = dismiss,
        )

        SettingsDialog.RESTORE_TEMPLATES -> RestoreTemplatesDialog(
            missing = state.missingDefaultTemplates,
            onConfirm = { onEvent(SettingsEvent.RestoreDefaultTemplatesConfirmed) },
            onDismiss = dismiss,
        )

        SettingsDialog.DELETE_ALL -> DeleteAllDataDialog(
            footprint = state.footprint,
            isDeleting = state.isDeleting,
            onConfirm = { onEvent(SettingsEvent.DeleteAllConfirmed) },
            onDismiss = dismiss,
        )
    }
}

/** Settings' own top bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsTopBar(onBack: () -> Unit) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_title),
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

/** Tall enough to capture the whole screen; a preview clips at the device height otherwise. */
private const val FULL_SCREEN_HEIGHT_DP = 2400

@Preview(name = "Settings", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SettingsScreenPreview() {
    TitanTheme {
        SettingsScreen(
            state = SettingsUiState(healthConnectOffered = true),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}

/** Every label at twice its size. */
@Preview(
    name = "Settings - twice the font",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP * 2,
    fontScale = 2f,
)
@Composable
fun SettingsScreenLargeFontPreview() {
    TitanTheme {
        SettingsScreen(
            state = SettingsUiState(healthConnectOffered = true),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}

@Preview(name = "Settings - dark, imperial", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SettingsScreenDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK, unitSystem = UnitSystem.IMPERIAL) {
        SettingsScreen(
            state = SettingsUiState(
                healthConnectOffered = true,
                preferences = UserPreferences(
                    theme = ThemePreference.DARK,
                    unitSystem = UnitSystem.IMPERIAL,
                    defaultRestDuration = 180.seconds,
                    barWeight = 20_411_657,
                    trainingGoal = TrainingGoal.HYPERTROPHY,
                ),
                missingDefaultTemplates = listOf("Legs", "Arms"),
            ),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}

@Preview(name = "Settings - delete confirmation", showBackground = true)
@Composable
fun SettingsScreenDeleteDialogPreview() {
    TitanTheme {
        SettingsScreen(
            state = SettingsUiState(
                healthConnectOffered = true,
                dialog = SettingsDialog.DELETE_ALL,
                footprint = DataFootprint(
                    sessions = 184,
                    sets = 2_140,
                    templates = 6,
                    personalRecords = 23,
                    customExercises = 2,
                    bodyMeasurements = 61,
                ),
            ),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}

@Preview(name = "Settings - notifications blocked", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun SettingsScreenNotificationsBlockedPreview() {
    TitanTheme {
        SettingsScreen(
            state = SettingsUiState(
                healthConnectOffered = true,
                preferences = UserPreferences(
                    notifications = NotificationPreferences(
                        enabled = setOf(NotificationKind.REST_TIMER, NotificationKind.REMINDERS),
                    ),
                ),
                notificationPermission = NotificationPermissionState.DENIED,
            ),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}

@Preview(name = "Settings - theme picker", showBackground = true)
@Composable
fun SettingsScreenThemeDialogPreview() {
    TitanTheme {
        SettingsScreen(
            state = SettingsUiState(dialog = SettingsDialog.THEME),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}

@Preview(name = "Settings - restore default templates", showBackground = true)
@Composable
fun SettingsScreenRestoreTemplatesDialogPreview() {
    TitanTheme {
        SettingsScreen(
            state = SettingsUiState(
                healthConnectOffered = true,
                dialog = SettingsDialog.RESTORE_TEMPLATES,
                missingDefaultTemplates = listOf("Legs", "Push", "HIIT"),
            ),
            appVersion = "1.0",
            onEvent = {},
            onBack = {},
            onOpenBackup = {},
            onOpenImport = {},
            onOpenLink = {},
            onOpenNotificationSettings = {},
            onOpenReminders = {},
            onOpenLicences = {},
            onOpenHealthConnect = {},
        )
    }
}
