package com.titan.feature.progression.body.component

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.validation.BodyMeasurementValidator
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.SheetDragHandle
import com.titan.core.ui.format.editedFigure
import com.titan.core.ui.format.formatLengthValue
import com.titan.core.ui.format.formatPercentTenthsValue
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.lengthSuffix
import com.titan.core.ui.format.parseLengthMillimetres
import com.titan.core.ui.format.parsePercentTenths
import com.titan.core.ui.format.parseWeightMilligrams
import com.titan.core.ui.format.percentSuffix
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.body.BodySite
import com.titan.feature.progression.body.NEW_ENTRY

/** The log form, in a bottom sheet. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MeasurementFormSheet(
    entry: BodyMeasurement,
    onSave: (BodyMeasurement) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = modifier,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = { SheetDragHandle() },
    ) {
        MeasurementForm(entry = entry, onSave = onSave, onCancel = onDismiss, isSaving = isSaving)
    }
}

/**
 * Weight, nine circumferences, body fat and a note. An entry is stamped when it is logged, and the history is ordered
 * by that stamp.
 *
 * Proof: `figures/untouched-figure-is-kept`.
 */
@Composable
fun MeasurementForm(
    entry: BodyMeasurement,
    onSave: (BodyMeasurement) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
    isSaving: Boolean = false,
) {
    val unitSystem = LocalUnitSystem.current

    val shownWeight = rememberSaveable(entry, unitSystem) {
        entry.weight?.let { formatWeightValue(it, unitSystem) }.orEmpty()
    }
    var weightText by rememberSaveable(entry, unitSystem) { mutableStateOf(shownWeight) }
    val shownSites = BodySite.entries.associateWith { site ->
        rememberSaveable(entry, unitSystem) { site.of(entry).seed(unitSystem) }
    }
    val siteTexts = shownSites.mapValues { (_, shown) ->
        rememberSaveable(entry, unitSystem) { mutableStateOf(shown) }
    }
    var bodyFatText by rememberSaveable(entry, unitSystem) {
        mutableStateOf(entry.bodyFat?.let(::formatPercentTenthsValue).orEmpty())
    }
    var notesText by rememberSaveable(entry) { mutableStateOf(entry.notes.orEmpty()) }

    val weight = weightText.parsed(WEIGHT_RANGE) { text ->
        editedFigure(text, entry.weight, { shownWeight }) {
            parseWeightMilligrams(it, unitSystem)
        }
    }
    val sites = siteTexts.mapValues { (site, text) ->
        text.value.parsedLength(site.of(entry), shownSites.getValue(site), unitSystem)
    }
    val bodyFat = bodyFatText.parsed(BODY_FAT_RANGE, ::parsePercentTenths)

    val figures = listOf(weight, bodyFat) + sites.values
    val canSave = figures.none { it.isError } && figures.any { it.value != null } && !isSaving

    val lengthUnit = unitSystem.lengthSuffix

    Column(
        modifier = modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = TitanTheme.spacing.screen)
            .padding(bottom = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        Text(
            text = if (entry.id == NEW_ENTRY) {
                stringResource(R.string.body_form_title_new)
            } else {
                stringResource(R.string.body_form_title_edit)
            },
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Eyebrow(text = formatSessionDate(entry.createdAt))

        MeasurementField(
            value = weightText,
            onValueChange = { weightText = it },
            label = stringResource(R.string.body_field_weight, unitSystem.weightSuffix),
            isError = weight.isError,
        )

        BodySite.entries.chunked(2).forEach { pair ->
            MeasurementFieldRow(
                fields = pair.map { site ->
                    { modifier: Modifier ->
                        MeasurementField(
                            value = siteTexts.getValue(site).value,
                            onValueChange = { siteTexts.getValue(site).value = it },
                            label = stringResource(site.field, lengthUnit),
                            isError = sites.getValue(site).isError,
                            modifier = modifier,
                        )
                    }
                },
            )
        }

        MeasurementField(
            value = bodyFatText,
            onValueChange = { bodyFatText = it },
            label = stringResource(R.string.body_field_body_fat, percentSuffix),
            isError = bodyFat.isError,
        )

        OutlinedTextField(
            value = notesText,
            onValueChange = { notesText = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text(text = stringResource(R.string.body_field_notes)) },
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            TextButton(onClick = onCancel, modifier = Modifier.weight(1f)) {
                Text(text = stringResource(R.string.body_form_cancel))
            }
            Button(
                onClick = {
                    onSave(
                        sites.entries.fold(entry) { edited, (site, figure) -> site.on(edited, figure.value) }.copy(
                            weight = weight.value,
                            bodyFat = bodyFat.value,
                            notes = notesText.trim().takeIf(String::isNotBlank),
                        ),
                    )
                },
                enabled = canSave,
                modifier = Modifier.weight(1f),
            ) {
                Text(text = stringResource(R.string.body_form_save))
            }
        }
    }
}

/** One numeric box. */
@Composable
private fun MeasurementField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    isError: Boolean,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        isError = isError,
        label = { Text(text = label) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
    )
}

/** Two boxes side by side, each given half the row. */
@Composable
private fun MeasurementFieldRow(fields: List<@Composable (Modifier) -> Unit>) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        fields.forEach { field -> field(Modifier.weight(1f)) }
        repeat(2 - fields.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** What is in a box, as the entry would store it: the canonical figure, or the fact that it is not one. */
private data class ParsedFigure<T>(
    val value: T?,
    val isError: Boolean,
)

/**
 * [this] read through [parse] and held to [range]. Blank is [ParsedFigure.value] null and not an error: every
 * measurement is independently optional, and an empty box is how a user says they did not take that one.
 */
private fun <T : Comparable<T>> String.parsed(
    range: ClosedRange<T>,
    parse: (String) -> T?,
): ParsedFigure<T> {
    if (isBlank()) return ParsedFigure(value = null, isError = false)

    val parsed = parse(this)
    return if (parsed == null || parsed !in range) {
        ParsedFigure(value = null, isError = true)
    } else {
        ParsedFigure(value = parsed, isError = false)
    }
}

/** A circumference box that showed [stored] as [shown], read in the tape unit and held to the shared bound. */
private fun String.parsedLength(
    stored: Int?,
    shown: String,
    unitSystem: UnitSystem,
): ParsedFigure<Int> =
    parsed(CIRCUMFERENCE_RANGE) { text ->
        editedFigure(text, stored, { shown }) {
            parseLengthMillimetres(it, unitSystem)
        }
    }

/** A stored circumference as the box shows it, or an empty box where there is none. */
private fun Int?.seed(unitSystem: UnitSystem): String = this?.let { formatLengthValue(it, unitSystem) }.orEmpty()

private val WEIGHT_RANGE = BodyMeasurementValidator.WEIGHT_MIN_MG..BodyMeasurementValidator.WEIGHT_MAX_MG
private val CIRCUMFERENCE_RANGE =
    BodyMeasurementValidator.CIRCUMFERENCE_MIN_MM..BodyMeasurementValidator.CIRCUMFERENCE_MAX_MM
private val BODY_FAT_RANGE = BodyMeasurementValidator.BODY_FAT_MIN..BodyMeasurementValidator.BODY_FAT_MAX

// Previews

@Preview(name = "Measurement form", showBackground = true, widthDp = 360, heightDp = 900)
@Preview(
    name = "Measurement form - dark",
    showBackground = true,
    widthDp = 360,
    heightDp = 900,
    uiMode = UI_MODE_NIGHT_YES,
)
@Composable
fun MeasurementFormPreview() {
    TitanTheme {
        MeasurementForm(entry = previewFormEntry(), onSave = {}, onCancel = {})
    }
}

private fun previewFormEntry(): BodyMeasurement =
    BodyMeasurement(
        id = NEW_ENTRY,
        weight = 78_400_000L,
        chest = 1_020,
        waist = 820,
        arm = 360,
        thigh = 580,
        bodyFat = 142,
        createdAt = PREVIEW_INSTANT,
        updatedAt = PREVIEW_INSTANT,
    )

/** A fixed instant. */
private const val PREVIEW_INSTANT = 1_777_000_000_000L
