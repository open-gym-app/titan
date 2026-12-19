package com.titan.feature.progression.body.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.milligramsPerUnit
import com.titan.core.ui.chart.ChangeDirection
import com.titan.core.ui.chart.ChartChange
import com.titan.core.ui.chart.ChartEntry
import com.titan.core.ui.chart.SeriesHeroCard
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.format.formatMonthAbbreviation
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.localDateOf
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.feature.progression.R
import kotlin.math.absoluteValue

/**
 * The hero: what the user weighs, and how that has moved across the window.
 *
 * @param weights the entries in the window that recorded a weight, oldest first.
 * @param latest the most recent weight recorded, in milligrams, or null when there is none.
 * @param change how far the weight moved across the window, in milligrams and signed, or null with fewer than two
 *   readings in it.
 */
@Composable
fun BodyWeightCard(
    weights: List<BodyMeasurement>,
    latest: Long?,
    change: Long?,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.body_weight_label)
    val unitSystem = LocalUnitSystem.current

    SeriesHeroCard(
        label = label,
        value = latest?.let { formatWeightValue(it, unitSystem) } ?: stringResource(R.string.body_no_reading),
        unit = latest?.let { unitSystem.weightSuffix },
        entries = weights.map { it.chartEntry() },
        change = change?.let { delta ->
            ChartChange(
                direction = ChangeDirection.of(delta.toDouble(), WEIGHT_ROUNDING * unitSystem.milligramsPerUnit),
                value = formatWeight(delta.absoluteValue, unitSystem),
            )
        },
        modifier = modifier,
    )
}

/** One weigh-in as a mark: the weight, the month it fell in, and the day a tooltip names it by. */
@Composable
private fun BodyMeasurement.chartEntry(): ChartEntry {
    val milligrams = requireNotNull(weight) { "a weight series holds only entries that recorded one" }

    return ChartEntry(
        value = milligrams.toFloat(),
        label = formatMonthAbbreviation(localDateOf(createdAt)),
        formattedValue = formatWeight(milligrams),
        caption = formatDayAndMonth(createdAt),
    )
}

/** Half of the last decimal a weight is drawn to. */
private const val WEIGHT_ROUNDING = 0.005
