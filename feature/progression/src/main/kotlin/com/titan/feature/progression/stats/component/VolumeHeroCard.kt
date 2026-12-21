package com.titan.feature.progression.stats.component

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.chart.ChangeDirection
import com.titan.core.ui.chart.ChartChange
import com.titan.core.ui.chart.ChartEntry
import com.titan.core.ui.chart.SeriesHeroCard
import com.titan.core.ui.format.formatMonthAbbreviation
import com.titan.core.ui.format.formatPercentChange
import com.titan.core.ui.format.formatVolume
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.feature.progression.R
import com.titan.feature.progression.stats.VolumeState

/** The hero: everything the period lifted, where it went week by week, and how that compares. */
@Composable
fun VolumeHeroCard(
    state: VolumeState,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.stats_volume_label)

    SeriesHeroCard(
        label = label,
        value = formatVolumeValue(state.total),
        unit = LocalUnitSystem.current.weightSuffix,
        entries = state.weeks.map { week ->
            ChartEntry(
                value = week.totalVolume.toFloat(),
                label = formatMonthAbbreviation(week.weekStart),
                formattedValue = formatVolume(week.totalVolume),
            )
        },
        change = state.changeRatio?.let { ratio ->
            ChartChange(
                direction = ChangeDirection.of(ratio, tolerance = PERCENT_ROUNDING),
                value = formatPercentChange(ratio),
            )
        },
        modifier = modifier,
    )
}

/** The smallest change the chip draws an arrow for: half a percentage point. */
private const val PERCENT_ROUNDING = 0.005
