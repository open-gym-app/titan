package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * "Delete this session?", for a finished session.
 *
 * @param title what the session is called, as the row or the recap draws it.
 * @param isImported whether the session came from Health Connect, which changes the last line.
 * @param isDeleting the delete is out.
 */
@Composable
fun DeleteSessionDialog(
    title: String,
    isImported: Boolean,
    isDeleting: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = { if (!isDeleting) onDismiss() },
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        title = { Text(text = stringResource(R.string.delete_session_title, title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                Text(
                    text = stringResource(R.string.delete_session_body),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    text = stringResource(
                        if (isImported) R.string.delete_session_body_imported else R.string.delete_session_body_health_connect,
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isDeleting) {
                Text(
                    text = stringResource(R.string.delete_session_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isDeleting) {
                Text(text = stringResource(R.string.delete_session_cancel))
            }
        },
    )
}

// Previews

@Preview(name = "Delete session dialog", widthDp = 360)
@Composable
fun DeleteSessionDialogPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        DeleteSessionDialog(title = "Push Day", isImported = false, isDeleting = false, onConfirm = {}, onDismiss = {})
    }
}

@Preview(name = "Delete session dialog - imported, dark", widthDp = 360)
@Composable
fun DeleteSessionDialogImportedDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        DeleteSessionDialog(
            title = "Morning run",
            isImported = true,
            isDeleting = false,
            onConfirm = {},
            onDismiss = {},
        )
    }
}
