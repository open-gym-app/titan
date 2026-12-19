package com.titan.feature.settings.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R

/**
 * A confirmation that cannot be given by accident: the destructive button stays inert until the user has typed a word.
 *
 * @param title the question, drawn in the error role.
 * @param body the sentence above the list of what is at stake.
 * @param requiredWord what has to be typed.
 * @param confirmLabel the destructive button's text when idle.
 * @param busyLabel its text while [isBusy].
 * @param isBusy the action is running: the field and both buttons go inert, and the dialog cannot be dismissed.
 * @param content what is at stake, drawn between [body] and the prompt.
 */
@Composable
fun TypedConfirmationDialog(
    title: String,
    body: String,
    requiredWord: String,
    confirmLabel: String,
    busyLabel: String,
    isBusy: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    val isArmed = typed.trim().equals(requiredWord, ignoreCase = true)

    AlertDialog(
        modifier = modifier,
        onDismissRequest = { if (!isBusy) onDismiss() },
        title = {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.error,
            )
        },
        text = {
            // Takes the dialog's initial focus, which keeps the warning in view.
            Column(
                modifier = Modifier
                    .focusTarget()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
            ) {
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                content()

                Text(
                    text = stringResource(R.string.settings_delete_dialog_prompt, requiredWord),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )

                OutlinedTextField(
                    value = typed,
                    onValueChange = { typed = it },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isBusy,
                    singleLine = true,
                    isError = typed.isNotBlank() && !isArmed,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Done,
                    ),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isArmed && !isBusy,
                onClick = onConfirm,
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error,
                ),
            ) {
                Text(text = if (isBusy) busyLabel else confirmLabel)
            }
        },
        dismissButton = {
            TextButton(enabled = !isBusy, onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_dialog_cancel))
            }
        },
    )
}
