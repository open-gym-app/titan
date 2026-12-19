package com.titan.feature.settings.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.DataFootprint
import com.titan.feature.settings.R

/**
 * The confirmation for the one action in the app that destroys something and puts nothing back.
 *
 * @param isDeleting the wipe is running.
 */
@Composable
fun DeleteAllDataDialog(
    footprint: DataFootprint,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TypedConfirmationDialog(
        title = stringResource(R.string.settings_delete_dialog_title),
        body = if (footprint.nothingToDelete) {
            stringResource(R.string.settings_delete_dialog_body_empty)
        } else {
            stringResource(R.string.settings_delete_dialog_body)
        },
        requiredWord = stringResource(R.string.settings_delete_dialog_word),
        confirmLabel = stringResource(R.string.settings_delete_dialog_confirm),
        busyLabel = stringResource(R.string.settings_delete_in_progress),
        isBusy = isDeleting,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        FootprintList(
            footprint = footprint,
            settingsLine = stringResource(R.string.settings_delete_dialog_settings_line),
            includePhotos = true,
        )
    }
}
