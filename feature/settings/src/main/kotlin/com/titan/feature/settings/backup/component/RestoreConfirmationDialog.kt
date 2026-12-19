package com.titan.feature.settings.backup.component

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.DataFootprint
import com.titan.feature.settings.R
import com.titan.feature.settings.component.FootprintList
import com.titan.feature.settings.component.TypedConfirmationDialog

/**
 * The confirmation between picking a backup file and having it replace the device.
 *
 * @param footprint what is on the device now.
 * @param documentName what the provider calls the chosen file, already made safe to draw, or null while it has not
 *   said; the line is left out until then.
 * @param isRestoring the restore is running.
 */
@Composable
fun RestoreConfirmationDialog(
    footprint: DataFootprint,
    documentName: String?,
    isRestoring: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    TypedConfirmationDialog(
        title = stringResource(R.string.backup_restore_dialog_title),
        body = if (footprint.isEmpty) {
            stringResource(R.string.backup_restore_dialog_body_empty)
        } else {
            stringResource(R.string.backup_restore_dialog_body)
        },
        requiredWord = stringResource(R.string.backup_restore_dialog_word),
        confirmLabel = stringResource(R.string.backup_restore_dialog_confirm),
        busyLabel = stringResource(R.string.backup_restore_in_progress),
        isBusy = isRestoring,
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        modifier = modifier,
    ) {
        if (documentName != null) {
            Text(
                text = stringResource(R.string.backup_restore_dialog_file, documentName),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        FootprintList(
            footprint = footprint,
            settingsLine = stringResource(R.string.backup_restore_dialog_settings_line),
        )
    }
}
