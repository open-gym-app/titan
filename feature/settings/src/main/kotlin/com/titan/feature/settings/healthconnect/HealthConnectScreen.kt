package com.titan.feature.settings.healthconnect

import android.content.ActivityNotFoundException
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.health.connect.client.PermissionController
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.PreferenceGroup
import com.titan.core.ui.component.PreferenceRow
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R
import com.titan.feature.settings.healthconnect.component.BackfillDialog
import com.titan.feature.settings.healthconnect.component.BodyGroup
import com.titan.feature.settings.healthconnect.component.HistoryGroup
import com.titan.feature.settings.healthconnect.component.WorkoutsGroup
import kotlinx.coroutines.flow.filterNotNull

/** The Health Connect screen, wired to its ViewModel and to the system permission dialog. */
@Composable
fun HealthConnectRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HealthConnectViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        viewModel.onEvent(HealthConnectEvent.PermissionResult(it))
    }

    LaunchedEffect(state.permissionRequest) {
        if (!state.permissionRequest) return@LaunchedEffect
        viewModel.onEvent(HealthConnectEvent.PermissionRequestLaunched)
        try {
            launcher.launch(state.permissions)
        } catch (_: ActivityNotFoundException) {
            viewModel.onEvent(HealthConnectEvent.PermissionRequestFailed)
        }
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { viewModel.onEvent(HealthConnectEvent.Resumed) }

    HealthConnectScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onManageAccess = { context.startHealthConnectSettings() },
        onInstall = { context.startHealthConnectInstall() },
        modifier = modifier,
    )
}

/**
 * The whole screen, stateless: it renders [state] and reports [HealthConnectEvent]s.
 *
 * @param onManageAccess opens Health Connect's own settings for this app.
 * @param onInstall opens Health Connect's store listing, to install or update it.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthConnectScreen(
    state: HealthConnectUiState,
    onEvent: (HealthConnectEvent) -> Unit,
    onBack: () -> Unit,
    onManageAccess: () -> Unit,
    onInstall: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val message = state.message?.let { state.messageId to it.text() }

    val currentMessage by rememberUpdatedState(message)
    LaunchedEffect(Unit) {
        snapshotFlow { currentMessage }
            .filterNotNull()
            .collect { (_, text) ->
                onEvent(HealthConnectEvent.MessageShown)
                snackbarHostState.showSnackbar(text)
            }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { HealthConnectTopBar(onBack = onBack) },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            Text(
                text = stringResource(R.string.health_connect_intro),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                state.availability == HealthConnectAvailability.NOT_INSTALLED -> InstallGroup(onInstall = onInstall)

                state.availability != HealthConnectAvailability.AVAILABLE -> Text(
                    text = stringResource(R.string.health_connect_unavailable),
                    style = MaterialTheme.typography.bodyMedium,
                )

                state.granted == null -> Unit

                state.isConnected -> {
                    WorkoutsGroup(state = state, onEvent = onEvent, onManageAccess = onManageAccess)
                    BodyGroup(state = state, onEvent = onEvent, onManageAccess = onManageAccess)
                    HistoryGroup(state = state, onEvent = onEvent)
                    AccessGroup(canDisconnect = state.canDisconnect, onEvent = onEvent, onManageAccess = onManageAccess)
                }

                else -> ConnectGroup(refused = state.refused, onEvent = onEvent, onManageAccess = onManageAccess)
            }
        }
    }

    if (state.rationaleOpen) {
        HealthConnectRationaleDialog(
            onContinue = { onEvent(HealthConnectEvent.RationaleAccepted) },
            onDismiss = { onEvent(HealthConnectEvent.RationaleDismissed) },
        )
    }

    if (state.setsDialogOpen && state.canWriteExercise && state.setsSupported) {
        SetSharingDialog(
            onAccept = { onEvent(HealthConnectEvent.SetSharingAccepted) },
            onDismiss = { onEvent(HealthConnectEvent.SetSharingDismissed) },
        )
    }

    val backfillDialog = state.backfillDialog
    if (backfillDialog != null && state.isConnected) {
        BackfillDialog(state = state, dialog = backfillDialog, onEvent = onEvent)
    }
}

@Composable
private fun InstallGroup(onInstall: () -> Unit) {
    PreferenceGroup(title = stringResource(R.string.health_connect_group_connection)) {
        PreferenceRow(
            label = stringResource(R.string.health_connect_install),
            supporting = stringResource(R.string.health_connect_install_detail),
            external = true,
            onClick = onInstall,
        )
    }
}

/** "Connect", and after a refusal the way to Health Connect's settings above it. */
@Composable
private fun ConnectGroup(
    refused: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.health_connect_group_connection)) {
        if (refused) {
            PreferenceRow(
                label = stringResource(R.string.health_connect_refused),
                supporting = stringResource(R.string.health_connect_refused_detail),
                external = true,
                onClick = onManageAccess,
            )
            HairlineDivider()
        }
        PreferenceRow(
            label = stringResource(R.string.health_connect_connect),
            supporting = stringResource(R.string.health_connect_connect_detail),
            onClick = { onEvent(HealthConnectEvent.ConnectRequested) },
        )
    }
}

/** The two ways out. */
@Composable
private fun AccessGroup(
    canDisconnect: Boolean,
    onEvent: (HealthConnectEvent) -> Unit,
    onManageAccess: () -> Unit,
) {
    PreferenceGroup(title = stringResource(R.string.health_connect_group_connection)) {
        PreferenceRow(
            label = stringResource(R.string.health_connect_manage),
            supporting = stringResource(R.string.health_connect_manage_detail),
            external = true,
            onClick = onManageAccess,
        )
        HairlineDivider()
        PreferenceRow(
            label = stringResource(R.string.health_connect_disconnect),
            supporting = if (canDisconnect) {
                stringResource(R.string.health_connect_disconnect_detail)
            } else {
                stringResource(R.string.health_connect_disconnect_in_settings_detail)
            },
            external = !canDisconnect,
            destructive = true,
            onClick = if (canDisconnect) {
                { onEvent(HealthConnectEvent.DisconnectRequested) }
            } else {
                onManageAccess
            },
        )
    }
}

/** What Titan will read and write, said before Health Connect's own dialog asks. */
@Composable
internal fun HealthConnectRationaleDialog(
    onContinue: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.health_connect_rationale_title)) },
        text = {
            Text(
                text = stringResource(R.string.health_connect_rationale_body),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onContinue) {
                Text(text = stringResource(R.string.health_connect_rationale_continue))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.health_connect_rationale_cancel))
            }
        },
    )
}

/** What sharing sets sends, said before the user agrees to it. */
@Composable
private fun SetSharingDialog(
    onAccept: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.health_connect_sets_dialog_title)) },
        text = {
            Text(
                text = stringResource(R.string.health_connect_sets_dialog_body),
                modifier = Modifier.verticalScroll(rememberScrollState()),
            )
        },
        confirmButton = {
            TextButton(onClick = onAccept) {
                Text(text = stringResource(R.string.health_connect_sets_dialog_accept))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.health_connect_rationale_cancel))
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HealthConnectTopBar(onBack: () -> Unit) {
    Column {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.settings_health_connect),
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

@Composable
private fun HealthConnectMessage.text(): String =
    when (this) {
        is HealthConnectMessage.Imported -> if (count == 0) {
            stringResource(R.string.health_connect_imported_none)
        } else {
            pluralStringResource(R.plurals.health_connect_imported, count, count)
        }

        is HealthConnectMessage.ImportedMeasurements -> if (count == 0) {
            stringResource(R.string.health_connect_imported_measurements_none)
        } else {
            pluralStringResource(R.plurals.health_connect_imported_measurements, count, count)
        }

        HealthConnectMessage.ImportFailed -> stringResource(R.string.health_connect_import_failed)

        HealthConnectMessage.SetSharingFailed -> stringResource(R.string.health_connect_sets_failed)

        HealthConnectMessage.DisconnectFailed -> stringResource(R.string.health_connect_disconnect_failed)

        HealthConnectMessage.BackfillCountFailed -> stringResource(R.string.health_connect_backfill_count_failed)

        HealthConnectMessage.BackfillStartFailed -> stringResource(R.string.health_connect_backfill_start_failed)

        HealthConnectMessage.RequestFailed -> stringResource(R.string.health_connect_request_failed)
    }
