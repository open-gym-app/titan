package com.titan.feature.history.plate.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateStock
import com.titan.core.ui.component.Eyebrow
import com.titan.core.ui.component.HairlineDivider
import com.titan.core.ui.component.SheetDragHandle
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.format.plateIncrement
import com.titan.core.ui.format.weightToMilligrams
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.history.R

/**
 * The two stored things the answer depends on: the bar, and what is on the rack.
 *
 * @param barWeight the empty bar, in milligrams.
 * @param inventory the rack as it stands.
 * @param message what went wrong, or null when nothing has.
 * @param onReset forget the stored rack.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EquipmentSheet(
    barWeight: Long,
    inventory: PlateInventory,
    onBarWeightChange: (Long) -> Unit,
    onPairsChange: (weight: Long, pairs: Int) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    ModalBottomSheet(
        modifier = modifier,
        onDismissRequest = onDismiss,
        sheetState = rememberBottomSheetState(
            initialValue = SheetValue.Hidden,
            enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded),
        ),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { SheetDragHandle() },
    ) {
        EquipmentPanel(
            barWeight = barWeight,
            inventory = inventory,
            onBarWeightChange = onBarWeightChange,
            onPairsChange = onPairsChange,
            onReset = onReset,
            message = message,
        )
    }
}

/** The sheet's contents, without the sheet. */
@Composable
fun EquipmentPanel(
    barWeight: Long,
    inventory: PlateInventory,
    onBarWeightChange: (Long) -> Unit,
    onPairsChange: (weight: Long, pairs: Int) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
    message: String? = null,
) {
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .navigationBarsPadding()
            .padding(horizontal = TitanTheme.spacing.screen)
            .padding(bottom = TitanTheme.spacing.section),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        if (message != null) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Eyebrow(text = stringResource(R.string.plate_equipment_bar))
        BarWeightRow(barWeight = barWeight, onChange = onBarWeightChange)

        Eyebrow(
            text = stringResource(R.string.plate_equipment_plates),
            modifier = Modifier.padding(top = TitanTheme.spacing.md),
        )
        inventory.stock.forEachIndexed { index, plate ->
            if (index > 0) HairlineDivider()
            PlateRow(
                plate = plate,
                rank = index,
                onChange = { pairs -> onPairsChange(plate.weight, pairs) },
            )
        }

        TextButton(onClick = onReset, modifier = Modifier.fillMaxWidth()) {
            Text(text = stringResource(R.string.plate_equipment_reset))
        }
    }
}

/** The bar: three presets, and a stepper for everything between them. */
@Composable
private fun BarWeightRow(
    barWeight: Long,
    onChange: (Long) -> Unit,
) {
    val unitSystem = LocalUnitSystem.current
    val step = weightToMilligrams(unitSystem.plateIncrement, unitSystem)

    Stepper(
        value = formatWeight(barWeight),
        onDecrease = { onChange((barWeight - step).coerceAtLeast(minOf(barWeight, step))) },
        onIncrease = { onChange((barWeight + step).coerceAtMost(maxOf(barWeight, UserPreferences.MAX_BAR_WEIGHT))) },
        decreaseDescription = stringResource(R.string.plate_bar_lighter),
        increaseDescription = stringResource(R.string.plate_bar_heavier),
    )

    FlowRow(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
        val presets = when (unitSystem) {
            UnitSystem.METRIC -> METRIC_BARS
            UnitSystem.IMPERIAL -> IMPERIAL_BARS
        }
        presets.forEach { preset ->
            val milligrams = weightToMilligrams(preset, unitSystem)
            FilterChip(
                selected = barWeight == milligrams,
                onClick = { onChange(milligrams) },
                label = {
                    Text(
                        text = formatWeight(milligrams, unitSystem),
                        style = TitanTheme.typography.numericSmall,
                    )
                },
            )
        }
    }
}

/** One size on the rack: its colour in the diagram, its weight, and how many pairs of it. */
@Composable
private fun PlateRow(
    plate: PlateStock,
    rank: Int,
    onChange: (Int) -> Unit,
) {
    val tone = TitanTheme.plateColors.toneFor(rank)
    val weight = formatWeight(plate.weight)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
    ) {
        Box(
            modifier = Modifier
                .size(SWATCH_SIZE)
                .background(tone.fill, RoundedCornerShape(SWATCH_RADIUS))
                .border(
                    width = HAIRLINE_WIDTH,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(SWATCH_RADIUS),
                ),
        )
        Text(
            text = weight,
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Stepper(
            value = formatCount(plate.pairs),
            onDecrease = { onChange((plate.pairs - 1).coerceAtLeast(0)) },
            onIncrease = { onChange((plate.pairs + 1).coerceAtMost(PlateStock.MAX_PAIRS)) },
            decreaseDescription = stringResource(R.string.plate_pairs_fewer, weight),
            increaseDescription = stringResource(R.string.plate_pairs_more, weight),
        )
    }
}

/** A `−`, a figure and a `+`. */
@Composable
private fun Stepper(
    value: String,
    onDecrease: () -> Unit,
    onIncrease: () -> Unit,
    decreaseDescription: String,
    increaseDescription: String,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = onDecrease) {
            Icon(
                imageVector = Icons.Default.Remove,
                contentDescription = decreaseDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Text(
            text = value,
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
            modifier = Modifier.width(STEPPER_VALUE_WIDTH),
        )
        IconButton(onClick = onIncrease) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = increaseDescription,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The bars people own, per unit system. */
private val METRIC_BARS = listOf(20.0, 15.0, 10.0)
private val IMPERIAL_BARS = listOf(45.0, 35.0, 25.0)

/** Wide enough for `102.5 kg`. */
private val STEPPER_VALUE_WIDTH = 84.dp

private val SWATCH_SIZE = 16.dp
private val SWATCH_RADIUS = 3.dp

// Previews

/** The panel. */
@Composable
private fun EquipmentCatalogue() {
    Surface(color = MaterialTheme.colorScheme.surfaceContainerLow) {
        EquipmentPanel(
            barWeight = PREVIEW_BAR_WEIGHT,
            inventory = PlateInventory.METRIC.withPairs(PREVIEW_MISSING_SIZE, 0),
            onBarWeightChange = {},
            onPairsChange = { _, _ -> },
            onReset = {},
        )
    }
}

@Preview(name = "Bar & plates", widthDp = 360, heightDp = 640)
@Composable
fun EquipmentPanelPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) { EquipmentCatalogue() }
}

@Preview(name = "Bar & plates, dark", widthDp = 360, heightDp = 640)
@Composable
fun EquipmentPanelDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) { EquipmentCatalogue() }
}

/** A 20 kg Olympic bar. */
private const val PREVIEW_BAR_WEIGHT = 20_000_000L
private const val PREVIEW_MISSING_SIZE = 20_000_000L
