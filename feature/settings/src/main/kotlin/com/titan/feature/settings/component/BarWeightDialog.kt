package com.titan.feature.settings.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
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
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.ui.format.editedFigure
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.format.formatWeightLimit
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.parseWeightMilligrams
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.format.weightToMilligrams
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.settings.R

/** The barbells the presets offer, per unit system. */
private val METRIC_BARS = listOf(20.0, 15.0, 10.0)
private val IMPERIAL_BARS = listOf(45.0, 35.0, 25.0)

/**
 * The bar weight the plate calculator works up from: three common bars, and a field for anything else.
 *
 * Proof: `figures/untouched-figure-is-kept`.
 *
 * @param onConfirm the new bar weight, in milligrams.
 */
@Composable
fun BarWeightDialog(
    barWeight: Long,
    unitSystem: UnitSystem,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shownText = rememberSaveable(barWeight, unitSystem) { formatWeightValue(barWeight, unitSystem) }
    var text by rememberSaveable(barWeight, unitSystem) { mutableStateOf(shownText) }
    var pickedPreset by rememberSaveable(barWeight, unitSystem) { mutableStateOf<Long?>(null) }

    val entered = pickedPreset ?: editedFigure(text, barWeight, { shownText }) {
        parseWeightMilligrams(it, unitSystem)
    }
    val milligrams = entered?.takeIf { it in 1..UserPreferences.MAX_BAR_WEIGHT }
    val isValid = milligrams != null

    AlertDialog(
        modifier = modifier,
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = stringResource(R.string.settings_bar_weight),
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                    val presets = when (unitSystem) {
                        UnitSystem.METRIC -> METRIC_BARS
                        UnitSystem.IMPERIAL -> IMPERIAL_BARS
                    }
                    presets.forEach { preset ->
                        val presetMilligrams = weightToMilligrams(preset, unitSystem)
                        val presetText = formatWeightValue(presetMilligrams, unitSystem)
                        FilterChip(
                            selected = milligrams == presetMilligrams,
                            onClick = {
                                text = presetText
                                pickedPreset = presetMilligrams
                            },
                            label = { Text(text = formatWeight(presetMilligrams, unitSystem)) },
                        )
                    }
                }

                OutlinedTextField(
                    value = text,
                    onValueChange = {
                        text = it
                        pickedPreset = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = text.isNotBlank() && !isValid,
                    label = {
                        Text(
                            text = stringResource(
                                R.string.settings_bar_weight_field_label,
                                unitSystem.weightSuffix,
                            ),
                        )
                    },
                    supportingText = if (text.isNotBlank() && !isValid) {
                        {
                            Text(
                                text = stringResource(
                                    R.string.settings_bar_weight_invalid,
                                    formatWeightLimit(UserPreferences.MAX_BAR_WEIGHT, unitSystem),
                                ),
                            )
                        }
                    } else {
                        null
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = isValid,
                onClick = { milligrams?.let(onConfirm) },
            ) {
                Text(text = stringResource(R.string.settings_dialog_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.settings_dialog_cancel))
            }
        },
    )
}
