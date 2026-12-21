package com.titan.feature.history.template.component

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.feature.history.R

/**
 * "Leave without saving?".
 *
 * @param isNew the editor is building a template.
 */
@Composable
internal fun DiscardTemplateEditsDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isNew: Boolean = false,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        title = { Text(text = stringResource(R.string.template_editor_discard_title)) },
        text = {
            Text(
                text = stringResource(
                    if (isNew) {
                        R.string.template_editor_discard_new_body
                    } else {
                        R.string.template_editor_discard_body
                    },
                ),
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text(
                    text = stringResource(R.string.template_editor_discard_confirm),
                    color = MaterialTheme.colorScheme.error,
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.template_editor_discard_cancel))
            }
        },
    )
}
