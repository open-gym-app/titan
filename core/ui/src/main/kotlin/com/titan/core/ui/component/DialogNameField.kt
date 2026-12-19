package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme

/**
 * The one-line field the app's naming dialogs are built from: a bordered box with a cursor in it.
 *
 * @param label what a screen reader reads for the field.
 * @param error the reason the value was refused, or null.
 */
@Composable
internal fun DialogNameField(
    name: String,
    onNameChange: (String) -> Unit,
    onConfirm: () -> Unit,
    label: String,
    placeholder: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    error: String? = null,
) {
    val shape = MaterialTheme.shapes.small
    val borderColor = if (error != null) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }

    // The state-based overload owns its text; this field is hoisted, and its caller may refuse an edit.
    @Suppress("DEPRECATION")
    BasicTextField(
        value = name,
        onValueChange = onNameChange,
        enabled = enabled,
        readOnly = !enabled,
        singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(
            color = MaterialTheme.colorScheme.onSurface,
        ),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { onConfirm() }),
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = label
                if (error != null) this.error(error)
            },
        decorationBox = { field ->
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                    .border(HAIRLINE_WIDTH, borderColor, shape)
                    .padding(horizontal = TitanTheme.spacing.lg, vertical = TitanTheme.spacing.xl),
            ) {
                if (name.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                field()
            }
        },
    )
}
