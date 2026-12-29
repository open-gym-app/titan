package com.titan.feature.progression.exercise.component

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.ExerciseEstimate
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.ui.chart.ChartCard
import com.titan.core.ui.chart.ChartDefaults
import com.titan.core.ui.chart.ChartEntry
import com.titan.core.ui.chart.ChartScale
import com.titan.core.ui.component.TitanBadge
import com.titan.core.ui.format.distanceUnitFor
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatDayAndMonth
import com.titan.core.ui.format.formatDistance
import com.titan.core.ui.format.formatDistanceValue
import com.titan.core.ui.format.formatEstimate
import com.titan.core.ui.format.formatEstimateValue
import com.titan.core.ui.format.formatMonthAbbreviation
import com.titan.core.ui.format.formatVolume
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.format.localDateOf
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme
import com.titan.feature.progression.R

/** The two charts: where the lift is going, and what each session cost. */
@Composable
fun ExerciseTrendCards(
    progression: ExerciseProgression,
    modifier: Modifier = Modifier,
) {
    val estimateLabel = stringResource(R.string.exercise_chart_estimate)
    val unitSystem = LocalUnitSystem.current
    val unitSuffix = unitSystem.weightSuffix
    val measure = AttemptMeasure.of(progression.attempts)

    if (measure != AttemptMeasure.VOLUME) {
        TimedTrendCard(progression = progression, measure = measure, modifier = modifier)
        return
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        ChartCard(
            label = estimateLabel,
            entries = progression.estimates.map { it.chartEntry() },
            scale = ChartScale.LINE,
            height = ChartDefaults.TALL_HEIGHT,
            formatValue = { milligrams -> formatEstimateValue(milligrams.toLong(), unitSystem) },
            trailing = { TitanBadge(text = unitSuffix) },
        )

        ChartCard(
            label = stringResource(R.string.exercise_chart_volume),
            entries = progression.attempts.map { it.chartEntry() },
            scale = ChartScale.BAR,
            formatValue = { milligrams -> formatVolumeValue(milligrams.toLong(), unitSystem) },
            trailing = { TitanBadge(text = unitSuffix) },
        )
    }
}

/** The one chart a timed exercise draws: distance or time per session, as bars against zero. */
@Composable
private fun TimedTrendCard(
    progression: ExerciseProgression,
    measure: AttemptMeasure,
    modifier: Modifier = Modifier,
) {
    val unitSystem = LocalUnitSystem.current
    val distanceUnit = unitSystem.distanceUnitFor(progression.attempts.maxOfOrNull { it.distance } ?: 0)
    val isDistance = measure == AttemptMeasure.DISTANCE

    ChartCard(
        label = stringResource(if (isDistance) R.string.exercise_chart_distance else R.string.exercise_chart_time),
        entries = progression.attempts.map { attempt ->
            val value = if (isDistance) attempt.distance else attempt.timedSeconds
            ChartEntry(
                value = value.toFloat(),
                label = formatMonthAbbreviation(localDateOf(attempt.finishedAt)),
                formattedValue = if (isDistance) formatDistance(value, distanceUnit) else formatClockValue(value),
                caption = formatDayAndMonth(attempt.finishedAt),
            )
        },
        scale = ChartScale.BAR,
        height = ChartDefaults.TALL_HEIGHT,
        formatValue = { value ->
            if (isDistance) formatDistanceValue(value.toLong(), distanceUnit) else formatClockValue(value.toLong())
        },
        trailing = if (isDistance) {
            { TitanBadge(text = distanceUnit.suffix) }
        } else {
            null
        },
        modifier = modifier,
    )
}

/** One projection as a mark: the estimate to plot, the month it fell in, and the weight a screen reader is given. */
@Composable
private fun ExerciseEstimate.chartEntry(): ChartEntry =
    ChartEntry(
        value = estimate.toFloat(),
        label = formatMonthAbbreviation(localDateOf(finishedAt)),
        formattedValue = formatEstimate(estimate),
        caption = formatDayAndMonth(finishedAt),
    )

/** One attempt as a bar: what the session moved, and when. */
@Composable
private fun ExerciseAttempt.chartEntry(): ChartEntry =
    ChartEntry(
        value = volume.toFloat(),
        label = formatMonthAbbreviation(localDateOf(finishedAt)),
        formattedValue = formatVolume(volume),
        caption = formatDayAndMonth(finishedAt),
    )
