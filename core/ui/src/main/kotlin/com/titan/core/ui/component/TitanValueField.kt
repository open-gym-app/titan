package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme

/**
 * The app's numeric cell: a filled box holding one figure, and nothing else.
 *
 * @param caption drawn under the box in the eyebrow role — `SETS`, `REPS`, `KG`.
 * @param placeholder what the box shows while it is empty.
 */
@Composable
fun TitanValueField(
    value: String,
    onValueChange: (String) -> Unit,
    description: String,
    keyboardType: KeyboardType,
    enabled: Boolean,
    error: String?,
    modifier: Modifier = Modifier,
    caption: String? = null,
    placeholder: String? = null,
    onDone: (() -> Unit)? = null,
) {
    val shape = MaterialTheme.shapes.extraSmall
    val border = if (error != null) MaterialTheme.colorScheme.error else Color.Transparent

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        // The state-based overload owns its text; this field is hoisted, and its caller may refuse an edit.
        @Suppress("DEPRECATION")
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            enabled = enabled,
            readOnly = !enabled,
            singleLine = true,
            textStyle = TitanTheme.typography.numeric.copy(
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            ),
            keyboardOptions = KeyboardOptions(
                keyboardType = keyboardType,
                imeAction = if (onDone != null) ImeAction.Done else ImeAction.Default,
            ),
            keyboardActions = KeyboardActions(onDone = onDone?.let { { it() } }),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .semantics {
                    contentDescription = description
                    if (error != null) this.error(error)
                },
            decorationBox = { field ->
                Box(
                    modifier = Modifier
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh, shape)
                        .border(HAIRLINE_WIDTH, border, shape)
                        .padding(vertical = TitanTheme.spacing.md),
                    contentAlignment = Alignment.Center,
                ) {
                    if (placeholder != null && value.isEmpty()) {
                        Text(
                            text = placeholder,
                            style = TitanTheme.typography.numeric,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            maxLines = 1,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clearAndSetSemantics { },
                        )
                    }
                    field()
                }
            },
        )

        if (caption != null) {
            Eyebrow(
                text = caption,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.clearAndSetSemantics { },
            )
        }
    }
}
