package com.titan.core.ui.chart

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.titan.core.ui.R
import com.titan.core.ui.theme.TitanTheme

/** The measurements the charts are drawn at. */
object ChartDefaults {

    /** The height of a chart sitting inside a card, under an eyebrow and a figure. */
    val HEIGHT: Dp = 72.dp

    /** The height of a chart that fills its card. */
    val TALL_HEIGHT: Dp = 88.dp

    /** The line's own weight. */
    val LINE_WIDTH: Dp = 2.dp

    /** The emphasised last point. */
    val POINT_RADIUS: Dp = 3.dp

    /** Every other point on the line. */
    val MINOR_POINT_RADIUS: Dp = 1.5.dp

    /** The gap between two bars, taken out of the bar's own width. */
    val BAR_GAP: Dp = 2.dp

    /** The narrowest a bar gets. */
    val MIN_BAR_WIDTH: Dp = 2.dp

    /** A zero bar still draws this much. */
    val BAR_BASELINE: Dp = 1.dp

    /** The touched point, ringed in the card's own surface. */
    val SELECTED_POINT_RADIUS: Dp = 4.dp

    /** How far a tooltip stands off the mark it points at. */
    val TOOLTIP_GAP: Dp = 6.dp

    /** The diameter of the XP ring. */
    val RING_SIZE: Dp = 80.dp

    /** The ring's stroke. */
    val RING_WIDTH: Dp = 5.dp
}

/** What a chart draws when there is not enough series to chart: a ruled band and a line saying so. */
@Composable
internal fun ChartPlaceholder(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = ChartDefaults.HEIGHT,
) {
    val spoken = stringResource(R.string.chart_description_empty, label)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clearAndSetSemantics { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = stringResource(R.string.chart_placeholder),
            style = TitanTheme.typography.numericSmall,
            color = MaterialTheme.colorScheme.outline,
            maxLines = 1,
        )
    }
}
