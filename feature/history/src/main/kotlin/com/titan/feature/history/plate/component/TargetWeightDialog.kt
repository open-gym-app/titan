package com.titan.feature.history.plate.component

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.titan.core.ui.format.editedFigure
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.parseWeightMilligrams
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.feature.history.R

/**
 * The target, typed.
 *
 * Proof: `figures/untouched-figure-is-kept`.
 *
 * @param onConfirm the new target, in milligrams.
 */
@Composable
fun TargetWeightDialog(
    target: Long,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val unitSystem = LocalUnitSystem.current

    val shownText = rememberSaveable(target, unitSystem) { formatWeightValue(target, unitSystem) }
    var text by rememberSaveable(target, unitSystem) { mutableStateOf(shownText) }

    val milligrams = editedFigure(text, target, { shownText }) {
        parseWeightMilligrams(it, unitSystem)
    }?.takeIf { it > 0 }

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.plate_target),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                isError = text.isNotBlank() && milligrams == null,
                label = {
                    Text(
                        text = stringResource(
                            R.string.plate_target_field_label,
                            unitSystem.weightSuffix,
                        ),
                    )
                },
                supportingText = if (text.isNotBlank() && milligrams == null) {
                    { Text(text = stringResource(R.string.plate_target_invalid)) }
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            )
        },
        confirmButton = {
            TextButton(enabled = milligrams != null, onClick = { milligrams?.let(onConfirm) }) {
                Text(text = stringResource(R.string.plate_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.plate_dialog_cancel))
            }
        },
    )
}
