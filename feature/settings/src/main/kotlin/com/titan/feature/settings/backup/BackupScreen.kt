package com.titan.feature.settings.backup

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.backup.model.ImportError
import com.titan.core.domain.model.DataFootprint
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.StatTile
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R
import com.titan.feature.settings.backup.component.AutoBackupSection
import com.titan.feature.settings.backup.component.RestoreConfirmationDialog
import com.titan.core.ui.R as CoreR

/**
 * Backup and restore, wired to its ViewModel and to the two system pickers it needs.
 *
 * @param appVersion the running build's version name, stamped into the export's envelope for diagnostics.
 */
@Composable
fun BackupRoute(
    appVersion: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: BackupViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.onEvent(BackupEvent.RestoreFileChosen(uri.toString()))
    }

    val saver = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument(BACKUP_MIME_TYPE)) { uri ->
        if (uri != null) viewModel.onEvent(BackupEvent.SaveDestinationChosen(uri.toString()))
    }

    BackupScreen(
        state = state,
        appVersion = appVersion,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onPickFile = { picker.launch(RESTORE_MIME_TYPES) },
        onSaveCopy = saver::launch,
        onShare = { fileName -> context.shareBackup(viewModel.exportedFile(fileName)) },
        modifier = modifier,
    )
}

/**
 * The whole screen, stateless: it renders [state] and reports [BackupEvent]s.
 *
 * @param onPickFile opens the system document picker.
 * @param onSaveCopy opens the "create document" picker, seeded with the export's file name.
 * @param onShare hands the named export to the system share sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackupScreen(
    state: BackupUiState,
    appVersion: String,
    onEvent: (BackupEvent) -> Unit,
    onBack: () -> Unit,
    onPickFile: () -> Unit,
    onSaveCopy: (String) -> Unit,
    onShare: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { BackupTopBar(onBack = onBack) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            FootprintCard(state.footprint)
            ExportSection(
                state = state,
                appVersion = appVersion,
                onEvent = onEvent,
                onSaveCopy = onSaveCopy,
                onShare = onShare,
            )
            AutoBackupSection(
                schedule = state.autoBackup,
                saveFailed = state.autoBackupSaveFailed,
                onToggle = { enabled -> onEvent(BackupEvent.AutoBackupToggled(enabled)) },
            )
            RestoreSection(state = state, onEvent = onEvent, onPickFile = onPickFile)
        }
    }

    if (state.pendingRestoreUri != null || state.phase.isRestoring) {
        RestoreConfirmationDialog(
            footprint = state.footprint,
            documentName = state.pendingRestoreName,
            isRestoring = state.phase.isRestoring,
            onConfirm = { onEvent(BackupEvent.RestoreConfirmed) },
            onDismiss = { onEvent(BackupEvent.RestoreDismissed) },
        )
    }
}

/** What is on the device: two counts, when it started, and roughly how much space it takes. */
@Composable
private fun FootprintCard(footprint: DataFootprint) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        SectionHeading(text = stringResource(R.string.backup_footprint_title))

        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            StatTile(
                label = stringResource(R.string.backup_stat_sessions),
                value = formatCount(footprint.sessions),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.backup_stat_sets),
                value = formatCount(footprint.sets),
                modifier = Modifier.weight(1f),
            )
        }

        val size = stringResource(
            R.string.backup_footprint_size,
            Formatter.formatShortFileSize(context, footprint.databaseBytes),
        )

        Text(
            text = footprint.trainingSince() + SUMMARY_SEPARATOR + size,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/** The export button, what it is doing, and what came of it. */
@Composable
private fun ExportSection(
    state: BackupUiState,
    appVersion: String,
    onEvent: (BackupEvent) -> Unit,
    onSaveCopy: (String) -> Unit,
    onShare: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        SectionHeading(text = stringResource(R.string.backup_export_title))
        Text(
            text = stringResource(R.string.backup_export_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = { onEvent(BackupEvent.ExportRequested(appVersion)) },
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.backup_export_action))
        }

        when (val phase = state.phase) {
            is BackupPhase.Exporting -> ProgressRow(
                label = stringResource(R.string.backup_exporting),
                completed = phase.rowsWritten,
                total = phase.rowsTotal,
            )

            BackupPhase.Saving -> ProgressRow(label = stringResource(R.string.backup_saving))

            else -> Unit
        }

        when (val outcome = state.lastExport) {
            null -> Unit

            is ExportOutcome.Succeeded -> ExportedCard(
                text = pluralStringResource(
                    R.plurals.backup_export_done,
                    outcome.rowsWritten.pluralQuantity(),
                    outcome.fileName,
                    formatCount(outcome.rowsWritten),
                ),
                warning = if (outcome.isRestorable) {
                    null
                } else {
                    stringResource(R.string.backup_export_too_large, restoreLimit())
                },
                isBusy = state.isBusy,
                onSaveCopy = { onSaveCopy(outcome.fileName) },
                onShare = { onShare(outcome.fileName) },
                onDismiss = { onEvent(BackupEvent.OutcomeDismissed) },
            )

            ExportOutcome.Failed -> OutcomeCard(
                text = stringResource(R.string.backup_export_failed),
                isError = true,
                onDismiss = { onEvent(BackupEvent.OutcomeDismissed) },
            )
        }

        when (state.lastSave) {
            null -> Unit

            SaveOutcome.Succeeded -> OutcomeCard(
                text = stringResource(R.string.backup_save_done),
                onDismiss = { onEvent(BackupEvent.OutcomeDismissed) },
            )

            SaveOutcome.Failed -> OutcomeCard(
                text = stringResource(R.string.backup_save_failed),
                isError = true,
                onDismiss = { onEvent(BackupEvent.OutcomeDismissed) },
            )
        }
    }
}

@Composable
private fun RestoreSection(
    state: BackupUiState,
    onEvent: (BackupEvent) -> Unit,
    onPickFile: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        SectionHeading(text = stringResource(R.string.backup_restore_title))
        Text(
            text = stringResource(R.string.backup_restore_detail),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        OutlinedButton(
            onClick = onPickFile,
            enabled = !state.isBusy,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(text = stringResource(R.string.backup_restore_action))
        }

        when (val phase = state.phase) {
            BackupPhase.Validating -> ProgressRow(label = stringResource(R.string.backup_validating))

            is BackupPhase.Importing -> ProgressRow(
                label = stringResource(R.string.backup_importing),
                completed = phase.rowsWritten,
                total = phase.rowsTotal,
            )

            else -> Unit
        }

        when (val outcome = state.lastRestore) {
            null -> Unit

            is RestoreOutcome.Succeeded -> OutcomeCard(
                text = pluralStringResource(
                    R.plurals.backup_restore_done,
                    outcome.rowsRestored.pluralQuantity(),
                    formatCount(outcome.rowsRestored),
                ),
                onDismiss = { onEvent(BackupEvent.OutcomeDismissed) },
            )

            is RestoreOutcome.Failed -> OutcomeCard(
                text = outcome.error.message(),
                isError = true,
                onDismiss = { onEvent(BackupEvent.OutcomeDismissed) },
            )
        }
    }
}

/** A determinate bar and the count under it, or an indeterminate one while the total is not yet known. */
@Composable
private fun ProgressRow(
    label: String,
    completed: Long = 0,
    total: Long = 0,
) {
    val spoken = if (total > 0) {
        stringResource(CoreR.string.figure_with_unit, label, progressPercent(completed, total))
    } else {
        label
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clearAndSetSemantics {
                contentDescription = spoken
                liveRegion = LiveRegionMode.Polite
            },
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (total > 0) {
            LinearProgressIndicator(
                progress = { completed.toFloat() / total.toFloat() },
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
    }
}

/**
 * The successful export: what it wrote, and the two things that can be done with it.
 *
 * @param warning what is wrong with the file, or null.
 * @param isBusy whether the copy is already running.
 */
@Composable
private fun ExportedCard(
    text: String,
    warning: String?,
    isBusy: Boolean,
    onSaveCopy: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit,
) {
    TitanCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(
                start = TitanTheme.spacing.card,
                top = TitanTheme.spacing.sm,
                bottom = TitanTheme.spacing.sm,
                end = TitanTheme.spacing.sm,
            ),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (warning != null) {
                Text(
                    text = warning,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(top = TitanTheme.spacing.xs, end = TitanTheme.spacing.sm),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = onSaveCopy, enabled = !isBusy) {
                    Text(text = stringResource(R.string.backup_save_copy_action))
                }
                TextButton(onClick = onShare, enabled = !isBusy) {
                    Text(text = stringResource(R.string.backup_share_action))
                }
                Spacer(modifier = Modifier.weight(1f))
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.backup_dismiss))
                }
            }
        }
    }
}

/**
 * The sentence left behind by the last export or restore, with a way to put it away. Four seconds is not long enough
 * for either.
 */
@Composable
private fun OutcomeCard(
    text: String,
    onDismiss: () -> Unit,
    isError: Boolean = false,
) {
    TitanCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(
                start = TitanTheme.spacing.card,
                top = TitanTheme.spacing.sm,
                bottom = TitanTheme.spacing.sm,
                end = TitanTheme.spacing.sm,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodyMedium,
                color = if (isError) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.backup_dismiss))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BackupTopBar(onBack: () -> Unit) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_backup),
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

// platform edges

/** Whether the phase is one the restore confirmation should stay up and inert for. */
private val BackupPhase.isRestoring: Boolean
    get() = this is BackupPhase.Validating || this is BackupPhase.Importing

private const val SUMMARY_SEPARATOR = " · "

// previews

private const val PREVIEW_APP_VERSION = "1.0"

/** Tall enough to capture the screen whole. */
private const val FULL_SCREEN_HEIGHT_DP = 1000

private val SAMPLE_FOOTPRINT = DataFootprint(
    sessions = 184,
    sets = 2_140,
    templates = 6,
    personalRecords = 23,
    customExercises = 2,
    bodyMeasurements = 61,
    firstSessionAt = 1_711_929_600_000,
    databaseBytes = 2_411_724,
)

@Preview(name = "Backup - idle", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Preview(name = "Backup - twice the font", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP * 2, fontScale = 2f)
@Composable
fun BackupScreenPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(footprint = SAMPLE_FOOTPRINT),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - nothing logged", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenEmptyPreview() {
    TitanTheme {
        BackupScreen(
            state = BackupUiState(),
            appVersion = PREVIEW_APP_VERSION,
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - exporting", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenExportingPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                phase = BackupPhase.Exporting(rowsWritten = 31_400, rowsTotal = 52_180),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - exported", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenExportedPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                lastExport = ExportOutcome.Succeeded(
                    fileName = "titan-backup-2026-09-06-1432.json",
                    rowsWritten = 52_180,
                ),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - exported, too large to restore", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenExportedTooLargePreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                lastExport = ExportOutcome.Succeeded(
                    fileName = "titan-backup-2026-09-06-1432.json",
                    rowsWritten = 252_180,
                    isRestorable = false,
                ),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

/** The copy in flight: an indeterminate bar, and the card's own buttons inert behind it. */
@Preview(name = "Backup - saving a copy", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenSavingPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                phase = BackupPhase.Saving,
                lastExport = ExportOutcome.Succeeded(
                    fileName = "titan-backup-2026-09-06-1432.json",
                    rowsWritten = 52_180,
                ),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - restore confirmation", showBackground = true)
@Composable
fun BackupScreenRestoreConfirmationPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                pendingRestoreUri = "content://downloads/titan-backup.json",
                pendingRestoreName = "titan-backup-2026-09-06-1432.json",
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - restoring", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenRestoringPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                phase = BackupPhase.Importing(rowsWritten = 12_000, rowsTotal = 52_180),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - restored", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenRestoredPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                lastRestore = RestoreOutcome.Succeeded(rowsRestored = 52_180),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(name = "Backup - unsupported version", showBackground = true, heightDp = FULL_SCREEN_HEIGHT_DP)
@Composable
fun BackupScreenUnsupportedVersionPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                lastRestore = RestoreOutcome.Failed(
                    ImportError.UnsupportedSchemaVersion(found = 2, supported = 1),
                ),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}

@Preview(
    name = "Backup - malformed file",
    showBackground = true,
    heightDp = FULL_SCREEN_HEIGHT_DP,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun BackupScreenMalformedPreview() {
    TitanTheme {
        BackupScreen(
            appVersion = PREVIEW_APP_VERSION,
            state = BackupUiState(
                footprint = SAMPLE_FOOTPRINT,
                lastRestore = RestoreOutcome.Failed(ImportError.MalformedJson("Unexpected EOF at 4211")),
            ),
            onEvent = {},
            onBack = {},
            onPickFile = {},
            onSaveCopy = {},
            onShare = {},
        )
    }
}
