package com.titan.feature.settings.reminder

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.titan.feature.settings.component.NotificationPermissionEffects
import com.titan.feature.settings.component.startAppNotificationSettings
import com.titan.feature.settings.component.startExactAlarmSettings

/** The reminder screen, wired to its ViewModel. */
@Composable
fun ReminderRoute(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReminderViewModel = hiltViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    NotificationPermissionEffects(
        request = state.permissionRequest,
        onRequestShown = { viewModel.onEvent(ReminderEvent.PermissionRequestShown) },
        onRecheck = { viewModel.onEvent(ReminderEvent.PermissionRechecked) },
    )

    ReminderScreen(
        state = state,
        onEvent = viewModel::onEvent,
        onBack = onBack,
        onOpenNotificationSettings = { context.startAppNotificationSettings() },
        onOpenExactAlarmSettings = { context.startExactAlarmSettings() },
        modifier = modifier,
    )
}
