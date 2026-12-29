package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.holdLoad
import com.titan.core.domain.model.pace
import com.titan.core.domain.model.withValue
import com.titan.core.ui.R
import com.titan.core.ui.format.distanceSuffix
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatDistanceValue
import com.titan.core.ui.format.formatEstimateValue
import com.titan.core.ui.format.formatNumber
import com.titan.core.ui.format.formatPaceChange
import com.titan.core.ui.format.formatPaceFigure
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.format.formatWeight
import com.titan.core.ui.format.formatWeightValue
import com.titan.core.ui.format.paceUnit
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.TitanTheme

/** A personal record as a figure on the end of a row: `PR` over `92 kg`, in the accent. */
@Composable
fun PrValue(
    record: PersonalRecord,
    modifier: Modifier = Modifier,
) {
    val value = record.formattedValue() ?: return
    val label = stringResource(R.string.pr_badge)
    val spoken = stringResource(R.string.pr_value_description, record.label(), value)

    Column(
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Eyebrow(text = label)
        Text(
            text = value,
            style = TitanTheme.typography.numeric,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/**
 * The record's figure, in the user's units — `92 kg`, `45 reps`, `5.2 km`, `5:27 /km`, `1:30 · +20 kg` — or null when
 * the record does not carry the one its own type is about.
 */
@Composable
@ReadOnlyComposable
fun PersonalRecord.formattedValue(): String? {
    val figure = formattedFigure() ?: return null
    if (type == PrType.MAX_WEIGHTED_HOLD) {
        val load = holdLoad ?: return null
        return stringResource(R.string.set_log_timed_with_load, figure, formatWeight(load))
    }
    val unit = recordUnit() ?: return figure
    return stringResource(R.string.figure_with_unit, figure, unit)
}

/** The record's figure without its unit — `92`, `45`, `5.2`, `5:27`, `30.0`. */
@Composable
@ReadOnlyComposable
fun PersonalRecord.formattedFigure(): String? =
    when (type) {
        PrType.MAX_WEIGHT -> weight?.let { formatWeightValue(it) }
        PrType.ESTIMATED_1RM -> estimated1Rm?.let { formatEstimateValue(it) }
        PrType.MAX_REPS -> reps?.let { formatNumber(it.toDouble(), REP_FRACTION_DIGITS) }
        PrType.MAX_VOLUME -> weight?.let { formatVolumeValue(it) }
        PrType.MAX_DISTANCE -> distance?.let { formatDistanceValue(it) }
        PrType.BEST_PACE -> pace?.let { formatPaceFigure(it, paceStyle, LocalUnitSystem.current) }
        PrType.MAX_DURATION -> duration?.let(::formatClockValue)
        PrType.MAX_WEIGHTED_HOLD -> duration?.takeIf { holdLoad != null }?.let(::formatClockValue)
    }

/**
 * What [formattedFigure] is measured in — `kg`, `reps`, `km`, `/km`, `km/h` — or null for a figure that carries its own
 * unit inside it.
 */
@Composable
@ReadOnlyComposable
fun PersonalRecord.recordUnit(): String? =
    when (type) {
        PrType.MAX_WEIGHT, PrType.ESTIMATED_1RM, PrType.MAX_VOLUME ->
            LocalUnitSystem.current.weightSuffix

        PrType.MAX_REPS -> reps?.let { pluralStringResource(R.plurals.pr_unit_reps, it) }

        PrType.MAX_DISTANCE -> distance?.let { distanceSuffix(it, LocalUnitSystem.current) }

        PrType.BEST_PACE -> paceUnit(paceStyle, LocalUnitSystem.current)

        PrType.MAX_DURATION -> null

        PrType.MAX_WEIGHTED_HOLD -> holdLoad?.let { stringResource(R.string.pr_added_load, formatWeight(it)) }
    }

/**
 * How much this record beat the one before it, signed and with its unit — `+12 kg`, `+0:30`, `−0:17 /km`, `+1.5 km/h` —
 * or null when it beat nothing, is a kind whose improvement is not drawn, or is a pace that beat the last by less than
 * a pace is shown to.
 */
@Composable
@ReadOnlyComposable
fun PersonalRecordEntry.formattedImprovement(): String? {
    if (record.type == PrType.BEST_PACE) {
        val previous = previousPace ?: return null
        val current = record.pace ?: return null
        val unitSystem = LocalUnitSystem.current
        val change = formatPaceChange(previous, current, record.paceStyle, unitSystem) ?: return null
        val withUnit = stringResource(R.string.figure_with_unit, change, paceUnit(record.paceStyle, unitSystem))
        val sign = if (record.paceStyle == PaceStyle.SPEED) R.string.pr_improvement_up else R.string.pr_improvement_down
        return stringResource(sign, withUnit)
    }
    val improvement = improvement ?: return null
    val asRecord = record.withValue(improvement) ?: return null
    return asRecord.formattedValue()?.let { stringResource(R.string.pr_improvement_up, it) }
}

/** A rep count is a whole number. */
private const val REP_FRACTION_DIGITS = 0

// Previews

private fun previewRecord(
    type: PrType,
    weight: Long? = null,
    reps: Int? = null,
) = PersonalRecord(
    id = type.ordinal.toLong(),
    exerciseId = 1,
    workoutSetId = 1,
    type = type,
    weight = weight,
    reps = reps,
    estimated1Rm = weight,
    achievedAt = 0,
)

@Preview(name = "PR value", widthDp = 360)
@Composable
fun PrValuePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        PrValueCatalogue()
    }
}

@Preview(name = "PR value, dark", widthDp = 360)
@Composable
fun PrValueDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        PrValueCatalogue()
    }
}

@Composable
private fun PrValueCatalogue() {
    Row(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xxl),
    ) {
        PrValue(previewRecord(PrType.MAX_WEIGHT, weight = 92_000_000))
        PrValue(previewRecord(PrType.MAX_REPS, reps = 45))
        PrValue(previewRecord(PrType.ESTIMATED_1RM, weight = 104_500_000))
    }
}

/** A run's pace, a ride's speed and a weighted hold. */
@Preview(name = "PR value, timed", widthDp = 360)
@Composable
fun PrValueTimedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(TitanTheme.spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xxl),
        ) {
            PrValue(previewTimedRecord(PrType.BEST_PACE, distance = 500_000, duration = 1_634))
            PrValue(
                previewTimedRecord(PrType.BEST_PACE, distance = 4_000_000, duration = 4_800)
                    .copy(paceStyle = PaceStyle.SPEED),
            )
            PrValue(previewTimedRecord(PrType.MAX_WEIGHTED_HOLD, weight = 20_000_000L * 90, duration = 90))
        }
    }
}

private fun previewTimedRecord(
    type: PrType,
    weight: Long? = null,
    distance: Long? = null,
    duration: Long? = null,
) = PersonalRecord(
    id = type.ordinal.toLong(),
    exerciseId = 1,
    workoutSetId = 1,
    type = type,
    weight = weight,
    distance = distance,
    duration = duration,
    achievedAt = 0,
)
