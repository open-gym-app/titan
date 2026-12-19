package com.titan.core.ui.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/**
 * What to call a template, and what it trains.
 *
 * @param name what is in the field.
 * @param category the chosen category, or null.
 * @param body an optional line above the field, for a caller with something to say about what is being saved.
 * @param error the reason the last attempt was refused, already worded for the user, or null.
 * @param isSaving the write is in flight.
 */
@Composable
fun TemplateNameDialog(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    title: String,
    confirmLabel: String,
    modifier: Modifier = Modifier,
    category: TemplateCategory? = null,
    onCategoryChange: (TemplateCategory?) -> Unit = {},
    body: String? = null,
    error: String? = null,
    isSaving: Boolean = false,
) {
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }

    val canSave = name.isNotBlank() && !isSaving

    TitanDialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        modifier = modifier,
        title = { Text(text = title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xxl)) {
                if (body != null) {
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                    DialogNameField(
                        name = name,
                        onNameChange = onNameChange,
                        onConfirm = { if (canSave) onConfirm() },
                        label = stringResource(R.string.template_name_label),
                        placeholder = stringResource(R.string.template_name_placeholder),
                        modifier = Modifier.focusRequester(focus),
                        enabled = !isSaving,
                        error = error,
                    )
                    if (error != null) {
                        Text(
                            text = error,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }

                TemplateCategoryPicker(
                    selected = category,
                    onSelect = onCategoryChange,
                    enabled = !isSaving,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm, enabled = canSave) {
                Text(text = confirmLabel, style = MaterialTheme.typography.labelLarge)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isSaving) {
                Text(
                    text = stringResource(R.string.template_name_cancel),
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        },
    )
}
