package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ExerciseStats
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.SessionStats
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.format.distanceSuffix
import com.titan.core.ui.format.formatAsElapsed
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatCount
import com.titan.core.ui.format.formatDistanceValue
import com.titan.core.ui.format.formatVolumeValue
import com.titan.core.ui.format.weightSuffix
import com.titan.core.ui.theme.LocalUnitSystem
import com.titan.core.ui.theme.PillShape
import com.titan.core.ui.theme.TitanTheme
import kotlin.time.Duration.Companion.seconds

/**
 * One figure in a box: `VOLUME`, `4,820`, `kg`.
 *
 * @param label the eyebrow.
 * @param value the figure.
 * @param unit what the figure is measured in, or a qualifier where there is no unit: `kg`, `total`, `done`.
 * @param accented paints the figure in the accent.
 * @param badge a tag beside the eyebrow: `NEW` on a record broken this session, `SOON` on one about to be.
 */
@Composable
fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    unit: String? = null,
    accented: Boolean = false,
    badge: String? = null,
) {
    val figure = if (unit == null) value else stringResource(R.string.figure_with_unit, value, unit)
    val spoken = stringResource(
        R.string.stat_description,
        label,
        listOfNotNull(badge, figure).joinToString(stringResource(R.string.spoken_separator)),
    )

    TitanCard(modifier = modifier.clearAndSetSemantics { contentDescription = spoken }) {
        Column(modifier = Modifier.padding(TitanTheme.spacing.card)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Eyebrow(text = label, modifier = Modifier.weight(1f))
                if (badge != null) TitanBadge(text = badge, tone = BadgeTone.ACCENT)
            }
            Text(
                text = value,
                style = TitanTheme.typography.numericLarge,
                color = if (accented) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = TitanTheme.spacing.xs),
            )
            if (unit != null) {
                Text(
                    text = unit,
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * One figure inline, in a pill: `12 sets`, `52m`, `4,820 kg`.
 *
 * @param description what a screen reader is given.
 */
@Composable
fun StatChip(
    value: String,
    modifier: Modifier = Modifier,
    label: String? = null,
    accented: Boolean = false,
    description: String? = null,
) {
    val container: Color = if (accented) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val content: Color = if (accented) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }
    val labelColor: Color = if (accented) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val spoken = description
        ?: label?.let { stringResource(R.string.figure_with_unit, value, it) }
        ?: value

    Row(
        modifier = modifier
            .clearAndSetSemantics { contentDescription = spoken }
            .background(color = container, shape = PillShape)
            .padding(horizontal = TitanTheme.spacing.md, vertical = TitanTheme.spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Text(text = value, style = TitanTheme.typography.numericSmall, color = content, maxLines = 1)
        if (label != null) {
            Text(
                text = label,
                style = TitanTheme.typography.numericSmall,
                color = labelColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * A personal-record tag: `PR`, or `PR · 1RM` when the record's kind is worth naming.
 *
 * @param kind what the record is of — [PersonalRecord.label] for a record in hand, which names a ride's best `Top
 *   speed` where the bare [PrType.label] could only say `Fastest` — or null for the bare `PR`.
 */
@Composable
fun PrBadge(
    modifier: Modifier = Modifier,
    kind: String? = null,
) {
    val badge = stringResource(R.string.pr_badge)
    val text = if (kind == null) badge else stringResource(R.string.badge_with_qualifier, badge, kind)
    val spoken = if (kind == null) {
        stringResource(R.string.pr_description_short)
    } else {
        stringResource(R.string.pr_description, kind)
    }

    TitanBadge(
        text = text,
        modifier = modifier.clearAndSetSemantics { contentDescription = spoken },
        tone = BadgeTone.ACCENT,
    )
}

/**
 * The figures a session is summarised by, as a row of chips: duration, sets, volume — and the time and the distance of
 * its timed sets where it has any.
 *
 * @param showDuration false drops the first chip.
 * @param announces whether the row is a live region.
 */
@Composable
fun SessionStatChips(
    stats: SessionStats,
    modifier: Modifier = Modifier,
    showDuration: Boolean = true,
    announces: Boolean = false,
) {
    val chips = statChips(stats, showDuration)
    val spoken = chips
        .map { (value, label) -> if (label == null) value else stringResource(R.string.figure_with_unit, value, label) }
        .joinToString(stringResource(R.string.exercise_meta_separator))

    FlowRow(
        modifier = if (announces) {
            modifier.clearAndSetSemantics {
                liveRegion = LiveRegionMode.Polite
                contentDescription = spoken
            }
        } else {
            modifier
        },
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
    ) {
        chips.forEach { (value, label) -> StatChip(value = value, label = label) }
    }
}

/** The chips [SessionStatChips] draws, as figure-and-label pairs, in order. */
@Composable
private fun statChips(
    stats: SessionStats,
    showDuration: Boolean,
): List<Pair<String, String?>> =
    listOfNotNull(
        (stats.durationSeconds.seconds.formatAsElapsed() to null).takeIf { showDuration },
        formatCount(stats.totalSets) to pluralStringResource(R.plurals.stat_sets_short, stats.totalSets),
        (formatVolumeValue(stats.totalVolume) to LocalUnitSystem.current.weightSuffix)
            .takeIf { showsVolume(stats.totalVolume, stats.timedSeconds, stats.totalDistance) },
        stats.totalDistance.takeIf { it > 0 }?.let { distance ->
            formatDistanceValue(distance) to distanceSuffix(distance, LocalUnitSystem.current)
        },
        stats.timedSeconds.takeIf { it > 0 }?.let { formatClockValue(it) to null },
    )

/**
 * The same figures as a grid of tiles, two to a row: the shape the session summary opens with.
 *
 * @param musclesWorked how many muscle groups the session touched, or null to draw the duration in that slot instead.
 */
@Composable
fun SessionStatGrid(
    stats: SessionStats,
    modifier: Modifier = Modifier,
    musclesWorked: Int? = null,
) {
    val unitSystem = LocalUnitSystem.current
    val tiles = buildList<@Composable (Modifier) -> Unit> {
        if (showsVolume(stats.totalVolume, stats.timedSeconds, stats.totalDistance)) {
            add { tile ->
                StatTile(
                    label = stringResource(R.string.stat_volume),
                    value = formatVolumeValue(stats.totalVolume),
                    unit = unitSystem.weightSuffix,
                    modifier = tile,
                )
            }
        }
        if (stats.totalDistance > 0) {
            add { tile ->
                StatTile(
                    label = stringResource(R.string.stat_distance),
                    value = formatDistanceValue(stats.totalDistance, unitSystem),
                    unit = distanceSuffix(stats.totalDistance, unitSystem),
                    modifier = tile,
                )
            }
        }
        if (stats.timedSeconds > 0) {
            add { tile ->
                StatTile(
                    label = stringResource(R.string.stat_time),
                    value = formatClockValue(stats.timedSeconds),
                    modifier = tile,
                )
            }
        }
        add { tile ->
            if (musclesWorked == null) {
                StatTile(
                    label = stringResource(R.string.stat_duration),
                    value = stats.durationSeconds.seconds.formatAsElapsed(),
                    modifier = tile,
                )
            } else {
                StatTile(
                    label = stringResource(R.string.stat_muscles),
                    value = formatCount(musclesWorked),
                    unit = stringResource(R.string.stat_muscles_unit),
                    modifier = tile,
                )
            }
        }
        add { tile ->
            StatTile(
                label = stringResource(R.string.stat_sets),
                value = formatCount(stats.totalSets),
                unit = stringResource(R.string.stat_sets_unit),
                modifier = tile,
            )
        }
        add { tile ->
            StatTile(
                label = stringResource(R.string.stat_exercises),
                value = formatCount(stats.exerciseBreakdown.size),
                unit = stringResource(R.string.stat_exercises_unit),
                modifier = tile,
            )
        }
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
    ) {
        tiles.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md)) {
                row.forEach { tile -> tile(Modifier.weight(1f)) }
            }
        }
    }
}

/** Whether a session's volume is worth quoting beside its other figures. */
internal fun showsVolume(
    totalVolume: Long,
    timedSeconds: Long,
    totalDistance: Long,
): Boolean = totalVolume > 0 || (timedSeconds <= 0 && totalDistance <= 0)

// Previews

private val PREVIEW_STATS = SessionStats(
    totalSets = 12,
    totalVolume = 4_820_000_000,
    durationSeconds = 3_144,
    exerciseBreakdown = List(8) { index ->
        ExerciseStats(sessionExerciseId = index + 1L, totalSets = 3, totalVolume = 600_000_000)
    },
)

@Preview(name = "Stats - summary grid", widthDp = 360)
@Composable
fun SessionStatGridPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            SessionStatGrid(stats = PREVIEW_STATS, modifier = Modifier.fillMaxWidth())
            SessionStatChips(stats = PREVIEW_STATS)
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
                PrBadge()
                PrBadge(kind = PrType.ESTIMATED_1RM.label())
                StatChip(value = "12", label = "week streak", accented = true)
            }
        }
    }
}

@Preview(name = "Stats - summary grid, dark", widthDp = 360)
@Composable
fun SessionStatGridDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            SessionStatGrid(stats = PREVIEW_STATS, modifier = Modifier.fillMaxWidth())
            SessionStatChips(stats = PREVIEW_STATS)
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm)) {
                PrBadge()
                PrBadge(kind = PrType.MAX_WEIGHT.label())
                StatChip(value = "12", label = "week streak", accented = true)
            }
        }
    }
}

/** A run: no volume to quote, and the distance and the time in its place. */
private val PREVIEW_CARDIO_STATS = SessionStats(
    totalSets = 1,
    totalVolume = 0,
    durationSeconds = 2_040,
    exerciseBreakdown = listOf(
        ExerciseStats(
            sessionExerciseId = 1L,
            totalSets = 1,
            totalVolume = 0,
            timedSeconds = 1_634,
            totalDistance = 500_000,
        ),
    ),
    timedSeconds = 1_634,
    totalDistance = 500_000,
)

@Preview(name = "Stats - a cardio session", widthDp = 360)
@Composable
fun SessionStatGridCardioPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(TitanTheme.spacing.screen),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
        ) {
            SessionStatGrid(stats = PREVIEW_CARDIO_STATS, modifier = Modifier.fillMaxWidth())
            SessionStatChips(stats = PREVIEW_CARDIO_STATS)
        }
    }
}

@Preview(name = "Stats - a single accented tile", widthDp = 360)
@Composable
fun StatTileAccentedPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        Row(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(TitanTheme.spacing.screen),
            horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.md),
        ) {
            StatTile(label = "Streak", value = "12", unit = "days", accented = true, modifier = Modifier.width(150.dp))
            StatTile(label = "Best", value = "21", unit = "days", modifier = Modifier.width(150.dp))
        }
    }
}
