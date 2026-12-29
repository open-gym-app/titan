package com.titan.feature.home.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.WeeklyVolume
import com.titan.core.ui.chart.ChartEntry
import com.titan.core.ui.chart.ChartPlot
import com.titan.core.ui.chart.ChartScale
import com.titan.core.ui.component.SectionHeading
import com.titan.core.ui.component.TitanCard
import com.titan.core.ui.format.formatMonthAbbreviation
import com.titan.core.ui.format.formatVolume
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.home.R

/**
 * What the last eight weeks lifted, one bar per week.
 *
 * @param weeks one bucket per week, ascending, untrained weeks included as zeroes.
 * @param onClick the card was tapped: the user wants the stats the chart is a glance at.
 */
@Composable
fun VolumeSection(
    weeks: List<WeeklyVolume>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val label = stringResource(R.string.home_volume_label)
    val entries = weeks.map { week ->
        ChartEntry(
            value = week.totalVolume.toFloat(),
            label = formatMonthAbbreviation(week.weekStart),
            formattedValue = formatVolume(week.totalVolume),
        )
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        SectionHeading(
            text = pluralStringResource(R.plurals.home_volume_heading, weeks.size, weeks.size),
        )

        TitanCard {
            ChartPlot(
                entries = entries,
                label = label,
                scale = ChartScale.BAR,
                modifier = Modifier
                    .clickable(
                        onClickLabel = stringResource(R.string.home_volume_open),
                        onClick = onClick,
                    )
                    .padding(TitanTheme.spacing.card),
            )
        }
    }
}
