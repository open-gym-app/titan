package com.titan.core.ui.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.format.formatAsLength
import com.titan.core.ui.format.formatClockValue
import com.titan.core.ui.format.formatDayOfMonth
import com.titan.core.ui.format.formatDistance
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.formatTimeOfDay
import com.titan.core.ui.format.formatVolume
import com.titan.core.ui.format.formatWeekday
import com.titan.core.ui.format.localDateOf
import com.titan.core.ui.theme.TitanTheme
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * One logged session, as a list shows it.
 *
 * @param name what the user called it, or null for a session started empty and never named.
 * @param startedAt epoch millis UTC, rendered in the device's zone.
 * @param duration how long the session ran, paused stretches included, matching
 *   [com.titan.core.domain.model.SessionSummary.durationMillis].
 * @param totalVolume milligram-reps, formatted in the ambient unit system.
 * @param timedSeconds the session's timed sets summed.
 * @param totalDistance the ground those sets covered, in centimetres.
 * @param hasRecord whether a personal record was set here.
 * @param isToday draws the rail in the accent.
 * @param onClick opens the session.
 * @param onLongClick what a long press does — the history's delete — or null for nothing.
 * @param onLongClickLabel what the long press does, in words.
 */
@Composable
fun SessionRow(
    name: String?,
    startedAt: Long,
    duration: Duration,
    totalSets: Int,
    totalVolume: Long,
    modifier: Modifier = Modifier,
    timedSeconds: Long = 0,
    totalDistance: Long = 0,
    hasRecord: Boolean = false,
    isToday: Boolean = false,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    onLongClickLabel: String? = null,
) {
    val title = name ?: formatTimeOfDay(startedAt)
    val work = workFigures(totalVolume = totalVolume, timedSeconds = timedSeconds, totalDistance = totalDistance)
    val meta = sessionMeta(duration = duration, totalSets = totalSets, work = work)
    val description = sessionDescription(
        title = title,
        startedAt = startedAt,
        duration = duration,
        totalSets = totalSets,
        work = work,
        hasRecord = hasRecord,
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(rowClick(onClick = onClick, onLongClick = onLongClick, onLongClickLabel = onLongClickLabel))
            .clearAndSetSemantics { contentDescription = description }
            .padding(horizontal = TitanTheme.spacing.card, vertical = TitanTheme.spacing.lg),
        horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DateRail(startedAt = startedAt, isToday = isToday)

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (hasRecord) PrBadge()
            }
            Text(
                text = meta,
                style = TitanTheme.typography.numericSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }

        if (onClick != null) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/**
 * How the row answers a tap and a long press: inert without [onClick], a plain click without [onLongClick], and both
 * otherwise.
 */
private fun rowClick(
    onClick: (() -> Unit)?,
    onLongClick: (() -> Unit)?,
    onLongClickLabel: String?,
): Modifier =
    when {
        onClick == null -> Modifier

        onLongClick == null -> Modifier.clickable(onClick = onClick)

        else -> Modifier.combinedClickable(
            onLongClickLabel = onLongClickLabel,
            onLongClick = onLongClick,
            onClick = onClick,
        )
    }

/** The day and its weekday, in their own column. */
@Composable
private fun DateRail(
    startedAt: Long,
    isToday: Boolean,
    modifier: Modifier = Modifier,
) {
    val date = localDateOf(startedAt)
    val color = if (isToday) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    Column(
        modifier = modifier.width(RAIL_WIDTH),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            text = formatDayOfMonth(date),
            style = TitanTheme.typography.numeric,
            color = color,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
        Eyebrow(text = formatWeekday(date), color = color)
    }
}

/** `52m · 12 sets · 4,820 kg`, or `35m · 1 set · 5 km · 27:14` for a run. */
@Composable
private fun sessionMeta(
    duration: Duration,
    totalSets: Int,
    work: List<String>,
): String {
    if (totalSets == 0) return duration.formatAsLength()

    val separator = stringResource(R.string.exercise_meta_separator)
    val sets = pluralStringResource(R.plurals.session_set_count, totalSets, totalSets)

    return (listOf(duration.formatAsLength(), sets) + work).joinToString(separator)
}

/**
 * What the session's sets did, as the figures that say so: the volume, the distance and the time, each where there is
 * any of it.
 */
@Composable
private fun workFigures(
    totalVolume: Long,
    timedSeconds: Long,
    totalDistance: Long,
): List<String> =
    listOfNotNull(
        formatVolume(totalVolume).takeIf { showsVolume(totalVolume, timedSeconds, totalDistance) },
        totalDistance.takeIf { it > 0 }?.let { formatDistance(it) },
        timedSeconds.takeIf { it > 0 }?.let(::formatClockValue),
    )

/** The whole row as one sentence, with the words the drawn row abbreviates. */
@Composable
private fun sessionDescription(
    title: String,
    startedAt: Long,
    duration: Duration,
    totalSets: Int,
    work: List<String>,
    hasRecord: Boolean,
): String {
    val parts = listOfNotNull(
        title,
        stringResource(R.string.pr_description_short).takeIf { hasRecord },
        formatSessionDate(startedAt),
        duration.formatAsLength(),
        pluralStringResource(R.plurals.session_set_count_description, totalSets, totalSets).takeIf { totalSets > 0 },
    ) + work.takeIf { totalSets > 0 }.orEmpty()

    return parts.joinToString(stringResource(R.string.plate_list_separator))
}

/** The width of the date rail. */
private val RAIL_WIDTH = 44.dp

// Previews

/** Midday UTC on a fixed date. */
private const val PREVIEW_STARTED_AT = 1_777_377_600_000L
private const val PREVIEW_VOLUME = 4_820_000_000L
private const val PREVIEW_SETS = 12

@Preview(name = "Session row", widthDp = 360)
@Composable
fun SessionRowPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        SessionRowCatalogue()
    }
}

@Preview(name = "Session row - dark", widthDp = 360)
@Composable
fun SessionRowDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        SessionRowCatalogue()
    }
}

/** The four shapes a row comes in: named, today, record-setting, and never named. */
@Composable
private fun SessionRowCatalogue() {
    TitanCard {
        SessionRow(
            name = "Push Day · Upper",
            startedAt = PREVIEW_STARTED_AT,
            duration = 52.minutes,
            totalSets = PREVIEW_SETS,
            totalVolume = PREVIEW_VOLUME,
            hasRecord = true,
            isToday = true,
            onClick = {},
        )
        HairlineDivider()
        SessionRow(
            name = "Pull Day",
            startedAt = 1_777_118_400_000L,
            duration = 48.minutes,
            totalSets = 14,
            totalVolume = 3_210_000_000L,
            onClick = {},
        )
        HairlineDivider()
        SessionRow(
            name = null,
            startedAt = 1_776_945_600_000L,
            duration = 94.minutes,
            totalSets = 21,
            totalVolume = 9_140_000_000L,
            onClick = {},
        )
    }
}
