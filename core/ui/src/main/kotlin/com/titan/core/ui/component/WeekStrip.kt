package com.titan.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.R
import com.titan.core.ui.format.formatDayOfMonth
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.weekdayInitial
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.TitanTheme
import java.time.LocalDate

/**
 * One week as seven cells, the trained days filled in.
 *
 * @param days the week, in the order it is drawn, starting on whatever day the caller's locale opens a week on.
 */
@Composable
fun WeekStrip(
    days: List<WeekDay>,
    modifier: Modifier = Modifier,
) {
    if (days.isEmpty()) return

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
            days.forEach { day ->
                Text(
                    text = weekdayInitial(day.date.dayOfWeek),
                    style = TitanTheme.typography.numericSmall,
                    color = MaterialTheme.colorScheme.outline,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    modifier = Modifier
                        .weight(1f)
                        .clearAndSetSemantics { },
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
            days.forEach { day -> DayCell(day) }
        }
    }
}

/** One day. */
@Composable
private fun RowScope.DayCell(
    day: WeekDay,
    modifier: Modifier = Modifier,
) {
    val trained = day.sessionCount > 0
    val container: Color = when {
        trained -> MaterialTheme.colorScheme.primaryContainer
        day.isFuture -> Color.Transparent
        else -> MaterialTheme.colorScheme.surfaceContainer
    }
    val content: Color = when {
        trained -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.outline
    }
    val ring: BorderStroke? = when {
        day.isToday -> BorderStroke(TODAY_RING, MaterialTheme.colorScheme.onSurface)
        day.isFuture -> BorderStroke(HAIRLINE_WIDTH, MaterialTheme.colorScheme.outlineVariant)
        else -> null
    }

    val spoken = when {
        trained -> pluralStringResource(
            R.plurals.calendar_day_sessions,
            day.sessionCount,
            formatSessionDate(day.date),
            day.sessionCount,
        )

        day.isFuture -> stringResource(R.string.calendar_day_upcoming, formatSessionDate(day.date))

        else -> stringResource(R.string.calendar_day_rest, formatSessionDate(day.date))
    }

    Box(
        modifier = modifier
            .weight(1f)
            .aspectRatio(1f)
            .background(color = container, shape = MaterialTheme.shapes.extraSmall)
            .then(
                if (ring != null) {
                    Modifier.border(border = ring, shape = MaterialTheme.shapes.extraSmall)
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) { contentDescription = spoken },
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = formatDayOfMonth(day.date),
            style = TitanTheme.typography.numericSmall,
            color = content,
            maxLines = 1,
        )
    }
}

/**
 * One day of a week, as the strip needs it.
 *
 * @param sessionCount how many sessions were logged that day.
 * @param isToday draws the cell with a ruled outline.
 * @param isFuture the day has not happened yet: drawn as an outline.
 */
@Immutable
data class WeekDay(
    val date: LocalDate,
    val sessionCount: Int = 0,
    val isToday: Boolean = false,
    val isFuture: Boolean = false,
)

/** Twice the hairline. */
private val TODAY_RING = 2.dp

// Previews

private val PREVIEW_MONDAY: LocalDate = LocalDate.of(2026, 4, 27)

/** Trained on Monday and Wednesday, today is Wednesday, and the rest of the week is ahead. */
private val PREVIEW_WEEK: List<WeekDay> = List(7) { offset ->
    val date = PREVIEW_MONDAY.plusDays(offset.toLong())
    WeekDay(
        date = date,
        sessionCount = if (offset == 0 || offset == 2) 1 else 0,
        isToday = offset == 2,
        isFuture = offset > 2,
    )
}

@Preview(name = "Week strip", widthDp = 360)
@Composable
fun WeekStripPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        WeekStripCatalogue()
    }
}

@Preview(name = "Week strip, dark", widthDp = 360)
@Composable
fun WeekStripDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        WeekStripCatalogue()
    }
}

@Composable
private fun WeekStripCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        WeekStrip(days = PREVIEW_WEEK)
        WeekStrip(
            days = PREVIEW_WEEK.mapIndexed { offset, day ->
                day.copy(sessionCount = 0, isToday = offset == 0, isFuture = offset > 0)
            },
        )
        WeekStrip(
            days = PREVIEW_WEEK.mapIndexed { offset, day ->
                day.copy(isToday = offset == 6, isFuture = false)
            },
        )
    }
}
