package com.titan.feature.progression.stats.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import com.titan.core.ui.component.StatTile
import com.titan.core.ui.format.formatAsLength
import com.titan.core.ui.format.formatAsTotal
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatMagnitude
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R
import com.titan.feature.progression.stats.SummaryState
import kotlin.time.Duration.Companion.milliseconds

/** The four figures under the hero: how often, how consistently, how well, how long. */
@Composable
fun StatsSummaryGrid(
    state: SummaryState,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            StatTile(
                label = stringResource(R.string.stats_sessions_label),
                value = formatCount(state.sessions),
                unit = stringResource(R.string.stats_sessions_caption),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.stats_frequency_label),
                value = formatMagnitude(state.averagePerWeek, RATE_DIGITS),
                unit = state.averageChange.frequencyCaption(),
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
            StatTile(
                label = stringResource(R.string.stats_records_label),
                value = formatCount(state.records.records),
                unit = pluralStringResource(
                    R.plurals.stats_records_caption,
                    state.records.exercises,
                    state.records.exercises,
                ),
                modifier = Modifier.weight(1f),
            )
            StatTile(
                label = stringResource(R.string.stats_time_label),
                value = state.trainingMillis.milliseconds.formatAsTotal(),
                unit = state.averageSessionCaption(),
                modifier = Modifier.weight(1f),
            )
        }
    }
}

/** `+0.4 vs prev`, `-0.2 vs prev`, or "this period" when there is nothing to compare against. */
@Composable
private fun Double?.frequencyCaption(): String =
    when {
        this == null -> stringResource(R.string.stats_caption_this_period)
        this < 0 -> stringResource(R.string.stats_frequency_caption_down, formatMagnitude(this, RATE_DIGITS))
        else -> stringResource(R.string.stats_frequency_caption_up, formatMagnitude(this, RATE_DIGITS))
    }

/** `52m / session`, or nothing to average over. */
@Composable
private fun SummaryState.averageSessionCaption(): String =
    if (sessions <= 0) {
        stringResource(R.string.stats_caption_this_period)
    } else {
        stringResource(
            R.string.stats_time_caption,
            (trainingMillis / sessions).milliseconds.formatAsLength(),
        )
    }

/** Days per week is read to a tenth of a day: `3.2`, and `+0.4` against the period before. */
private const val RATE_DIGITS = 1
