package com.titan.core.ui.component

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect

/**
 * The system's notification permission prompt, raised when a ViewModel asks for it.
 *
 * @param request the ViewModel wants the prompt raised.
 * @param onRequestShown the prompt has been raised.
 * @param onAnswered the user answered or dismissed it.
 */
@Composable
fun NotificationPermissionPrompt(
    request: Boolean,
    onRequestShown: () -> Unit,
    onAnswered: () -> Unit,
) {
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { onAnswered() },
    )

    LaunchedEffect(request) {
        if (!request) return@LaunchedEffect
        onRequestShown()
        launcher.launch(POST_NOTIFICATIONS)
    }
}

/** The permission the prompt asks for. */
private const val POST_NOTIFICATIONS = android.Manifest.permission.POST_NOTIFICATIONS
