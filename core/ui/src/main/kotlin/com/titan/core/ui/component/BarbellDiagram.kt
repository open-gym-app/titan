package com.titan.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.plate.PlateCount
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.ui.R
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme

/**
 * A loaded barbell, drawn to scale and mirrored.
 *
 * @param perSide what goes on one end, heaviest first.
 * @param denominations every size the rack knows, heaviest first, which fixes both the colour ramp and the scale.
 */
@Composable
fun BarbellDiagram(
    perSide: List<PlateCount>,
    denominations: List<Long>,
    modifier: Modifier = Modifier,
) {
    val heaviest = denominations.firstOrNull() ?: perSide.firstOrNull()?.weight ?: 1L
    val plates = perSide.flatMap { plate ->
        val rank = denominations.indexOf(plate.weight).takeIf { it >= 0 } ?: denominations.size
        List(plate.count) { LoadedPlate(weight = plate.weight, rank = rank) }
    }

    val description = barbellDescription(perSide)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(DIAGRAM_HEIGHT)
            .clearAndSetSemantics { contentDescription = description },
    ) {
        val natural = PLATE_WIDTH * plates.size * 2 + GRIP_WIDTH + COLLAR_WIDTH * 2
        val squeeze = if (natural > maxWidth) maxWidth / natural else 1f

        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth()
                .height(BAR_THICKNESS)
                .background(MaterialTheme.colorScheme.onSurface),
        )

        Row(
            modifier = Modifier.align(Alignment.Center),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            plates.asReversed().forEach { Plate(it, heaviest, squeeze) }
            Collar(squeeze)
            Box(Modifier.width(GRIP_WIDTH * squeeze))
            Collar(squeeze)
            plates.forEach { Plate(it, heaviest, squeeze) }
        }
    }
}

/** One plate on the bar, with its rank in the rack. */
private data class LoadedPlate(
    val weight: Long,
    val rank: Int,
)

/** One disc. */
@Composable
private fun Plate(
    plate: LoadedPlate,
    heaviest: Long,
    squeeze: Float,
) {
    val fraction = (plate.weight.toFloat() / heaviest).coerceIn(0f, 1f)
    val height = PLATE_MIN_HEIGHT + (PLATE_MAX_HEIGHT - PLATE_MIN_HEIGHT) * fraction
    val tone = TitanTheme.plateColors.toneFor(plate.rank)

    Surface(
        modifier = Modifier
            .padding(horizontal = PLATE_GAP * squeeze)
            .size(width = (PLATE_WIDTH - PLATE_GAP * 2) * squeeze, height = height),
        shape = RoundedCornerShape(PLATE_RADIUS),
        color = tone.fill,
        border = BorderStroke(HAIRLINE_WIDTH, MaterialTheme.colorScheme.outlineVariant),
    ) {
        if (height >= LABELLED_PLATE_HEIGHT && squeeze == 1f) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = formatWeightValue(plate.weight),
                    style = TitanTheme.typography.eyebrow,
                    color = tone.label,
                    maxLines = 1,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.requiredWidth(height).rotate(-QUARTER_TURN),
                )
            }
        }
    }
}

/** The collar that holds the plates on. */
@Composable
private fun Collar(squeeze: Float) {
    Box(
        modifier = Modifier
            .size(width = COLLAR_WIDTH * squeeze, height = COLLAR_HEIGHT)
            .background(MaterialTheme.colorScheme.onSurface),
    )
}

/** The whole bar as one sentence: what is on each end, biggest first, or that nothing is. */
@Composable
private fun barbellDescription(perSide: List<PlateCount>): String =
    if (perSide.isEmpty()) {
        stringResource(R.string.plate_diagram_empty)
    } else {
        val sizes = perSide.map { plate ->
            pluralStringResource(
                R.plurals.plate_count_description,
                plate.count,
                plate.count,
                formatWeight(plate.weight),
            )
        }
        stringResource(
            R.string.plate_diagram_loaded,
            sizes.joinToString(stringResource(R.string.plate_list_separator)),
        )
    }

// Metrics

/** Tall enough for the biggest plate plus the room a rotated label needs above and below it. */
private val DIAGRAM_HEIGHT = 128.dp

/** The shaft. */
private val BAR_THICKNESS = 5.dp

/** The knurled middle. */
private val GRIP_WIDTH = 100.dp

private val COLLAR_WIDTH = 8.dp
private val COLLAR_HEIGHT = 22.dp

/** One plate's slot, gaps included. */
private val PLATE_WIDTH = 17.dp
private val PLATE_GAP = 1.dp
private val PLATE_RADIUS = 2.dp

/** A change plate is small, not invisible. */
private val PLATE_MIN_HEIGHT = 20.dp

/** The heaviest size on the rack, whatever it is. */
private val PLATE_MAX_HEIGHT = 96.dp

/** Under this, a plate is not stamped. */
private val LABELLED_PLATE_HEIGHT = 56.dp

/** Degrees, anticlockwise. */
private const val QUARTER_TURN = 90f

// Previews

/** The metric rack, which is also the ramp: five sizes, heaviest first. */
private val PREVIEW_RACK = PlateInventory.METRIC.stock.map { it.weight }

@Composable
private fun BarbellCatalogue(perSide: List<PlateCount>) {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(vertical = TitanTheme.spacing.screen),
    ) {
        BarbellDiagram(perSide = perSide, denominations = PREVIEW_RACK)
    }
}

/** 142.5 kg: the shape the diagram exists for, with a change plate on the outside. */
private val PREVIEW_HEAVY = listOf(
    PlateCount(weight = 20_000_000, count = 3),
    PlateCount(weight = 1_250_000, count = 1),
)

@Preview(name = "Barbell - loaded", widthDp = 360)
@Composable
fun BarbellDiagramPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) { BarbellCatalogue(PREVIEW_HEAVY) }
}

@Preview(name = "Barbell - loaded, dark", widthDp = 360)
@Composable
fun BarbellDiagramDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) { BarbellCatalogue(PREVIEW_HEAVY) }
}

@Preview(name = "Barbell - a working set", widthDp = 360)
@Composable
fun BarbellDiagramWorkingPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        BarbellCatalogue(
            listOf(
                PlateCount(weight = 20_000_000, count = 1),
                PlateCount(weight = 10_000_000, count = 2),
            ),
        )
    }
}

@Preview(name = "Barbell - the bar alone", widthDp = 360)
@Composable
fun BarbellDiagramEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) { BarbellCatalogue(emptyList()) }
}

@Preview(name = "Barbell - more plates than fit", widthDp = 360)
@Composable
fun BarbellDiagramCrowdedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        BarbellCatalogue(
            listOf(
                PlateCount(weight = 20_000_000, count = 8),
                PlateCount(weight = 2_500_000, count = 2),
            ),
        )
    }
}
