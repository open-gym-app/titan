package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * What to call this workout.
 *
 * @param name what is in the field.
 * @param isSaving a write is in flight.
 * @param title what the dialog asks.
 */
@Composable
fun SessionNameDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
    title: String = stringResource(R.string.session_name_title),
) {
    TitanDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        modifier = modifier,
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                DialogNameField(
                    name = name,
                    onNameChange = onNameChange,
                    onConfirm = onConfirm,
                    label = stringResource(R.string.session_name_label),
                    placeholder = stringResource(R.string.session_name_placeholder),
                    enabled = !isSaving,
                )
                Text(
                    text = stringResource(R.string.session_name_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = !isSaving) {
                Text(text = stringResource(R.string.session_name_confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(text = stringResource(R.string.session_name_cancel))
            }
        },
    )
}
