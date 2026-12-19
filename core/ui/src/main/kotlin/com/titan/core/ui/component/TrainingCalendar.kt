package com.titan.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.testTag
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
import com.titan.core.ui.format.firstDayOfWeek
import com.titan.core.ui.format.formatDayOfMonth
import com.titan.core.ui.format.formatSessionDate
import com.titan.core.ui.format.weekdayInitials
import com.titan.core.ui.test.TitanTestTags
import com.titan.core.ui.theme.TitanTheme
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/**
 * A month of training, as a grid of days shaded by how much was done on each.
 *
 * @param month the page being shown.
 * @param days what was trained, keyed by day of month.
 * @param weekStart the day the locale's week opens on.
 * @param today drawn with a ruled outline, or null when the month on screen is not the one today is in.
 * @param onDayClick opens a day.
 */
@Composable
fun TrainingCalendar(
    month: YearMonth,
    days: Map<Int, TrainingDay>,
    modifier: Modifier = Modifier,
    today: LocalDate? = null,
    weekStart: DayOfWeek = firstDayOfWeek(),
    onDayClick: ((LocalDate) -> Unit)? = null,
) {
    val leadingBlanks = Math.floorMod(
        month.atDay(1).dayOfWeek.value - weekStart.value,
        DAYS_PER_WEEK,
    )
    val cells = leadingBlanks + month.lengthOfMonth()

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
            weekdayInitials(weekStart).forEach { initial ->
                Text(
                    text = initial,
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

        for (rowStart in 0 until cells step DAYS_PER_WEEK) {
            Row(horizontalArrangement = Arrangement.spacedBy(TitanTheme.spacing.xs)) {
                for (cell in rowStart until rowStart + DAYS_PER_WEEK) {
                    val dayOfMonth = cell - leadingBlanks + 1
                    if (cell < leadingBlanks || dayOfMonth > month.lengthOfMonth()) {
                        EmptyCell()
                    } else {
                        val date = month.atDay(dayOfMonth)
                        DayCell(
                            date = date,
                            day = days[dayOfMonth],
                            isToday = date == today,
                            onClick = onDayClick,
                        )
                    }
                }
            }
        }
    }
}

/** One day. */
@Composable
private fun RowScope.DayCell(
    date: LocalDate,
    day: TrainingDay?,
    isToday: Boolean,
    onClick: ((LocalDate) -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val container: Color = when (day?.load) {
        TrainingLoad.HEAVY -> MaterialTheme.colorScheme.primary
        TrainingLoad.LIGHT -> MaterialTheme.colorScheme.primaryContainer
        null -> MaterialTheme.colorScheme.surfaceContainer
    }
    val content: Color = when (day?.load) {
        TrainingLoad.HEAVY -> MaterialTheme.colorScheme.onPrimary
        TrainingLoad.LIGHT -> MaterialTheme.colorScheme.onPrimaryContainer
        null -> MaterialTheme.colorScheme.outline
    }

    val spoken = if (day == null) {
        stringResource(R.string.calendar_day_rest, formatSessionDate(date))
    } else {
        pluralStringResource(
            R.plurals.calendar_day_sessions,
            day.sessionCount,
            formatSessionDate(date),
            day.sessionCount,
        )
    }
    val open = onClick?.takeIf { day != null }
    val openLabel = stringResource(R.string.calendar_day_open)

    Box(
        modifier = modifier
            .weight(1f)
            .aspectRatio(1f)
            .background(color = container, shape = MaterialTheme.shapes.extraSmall)
            .then(
                if (isToday) {
                    Modifier.border(
                        width = TODAY_RING,
                        color = MaterialTheme.colorScheme.onSurface,
                        shape = MaterialTheme.shapes.extraSmall,
                    )
                } else {
                    Modifier
                },
            )
            .then(
                if (open != null) {
                    Modifier.clickable(onClickLabel = openLabel) { open(date) }
                } else {
                    Modifier
                },
            )
            .semantics(mergeDescendants = true) { contentDescription = spoken }
            .testTag(TitanTestTags.CALENDAR_DAY),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = formatDayOfMonth(date),
            style = TitanTheme.typography.numericSmall,
            color = content,
            maxLines = 1,
        )
    }
}

/** An empty cell, holding a column's width. */
@Composable
private fun RowScope.EmptyCell() {
    Box(modifier = Modifier.weight(1f).aspectRatio(1f))
}

/**
 * One day's training, as the grid needs it.
 *
 * @param sessionCount how many sessions were logged that day.
 * @param load how the day compares to the rest of the month.
 */
@Immutable
data class TrainingDay(
    val sessionCount: Int,
    val load: TrainingLoad,
)

/** How hard a day was, relative to the month it is in. */
enum class TrainingLoad {

    /** A trained day below the month's midpoint. */
    LIGHT,

    /** A trained day at or above half of the month's heaviest. */
    HEAVY,
}

private const val DAYS_PER_WEEK = 7

/** Twice the hairline. */
private val TODAY_RING = 2.dp

// Previews

private const val PREVIEW_YEAR = 2026
private const val PREVIEW_MONTH_OF_YEAR = 4
private const val PREVIEW_TODAY = 28

private val PREVIEW_MONTH: YearMonth = YearMonth.of(PREVIEW_YEAR, PREVIEW_MONTH_OF_YEAR)
private val PREVIEW_TODAY_DATE: LocalDate = PREVIEW_MONTH.atDay(PREVIEW_TODAY)

private val PREVIEW_DAYS: Map<Int, TrainingDay> = mapOf(
    2 to TrainingDay(1, TrainingLoad.LIGHT),
    4 to TrainingDay(1, TrainingLoad.HEAVY),
    7 to TrainingDay(1, TrainingLoad.LIGHT),
    9 to TrainingDay(1, TrainingLoad.HEAVY),
    11 to TrainingDay(1, TrainingLoad.LIGHT),
    14 to TrainingDay(1, TrainingLoad.HEAVY),
    16 to TrainingDay(1, TrainingLoad.LIGHT),
    18 to TrainingDay(2, TrainingLoad.HEAVY),
    21 to TrainingDay(1, TrainingLoad.LIGHT),
    23 to TrainingDay(1, TrainingLoad.HEAVY),
    25 to TrainingDay(1, TrainingLoad.LIGHT),
    28 to TrainingDay(1, TrainingLoad.HEAVY),
    30 to TrainingDay(1, TrainingLoad.LIGHT),
)

@Preview(name = "Training calendar", widthDp = 360)
@Composable
fun TrainingCalendarPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TrainingCalendar(
            month = PREVIEW_MONTH,
            days = PREVIEW_DAYS,
            today = PREVIEW_TODAY_DATE,
            onDayClick = {},
            modifier = Modifier.padding(TitanTheme.spacing.screen),
        )
    }
}

@Preview(name = "Training calendar - dark", widthDp = 360)
@Composable
fun TrainingCalendarDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        TrainingCalendar(
            month = PREVIEW_MONTH,
            days = PREVIEW_DAYS,
            today = PREVIEW_TODAY_DATE,
            onDayClick = {},
            modifier = Modifier.padding(TitanTheme.spacing.screen),
        )
    }
}

@Preview(name = "Training calendar - empty month", widthDp = 360)
@Composable
fun TrainingCalendarEmptyPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        TrainingCalendar(
            month = PREVIEW_MONTH,
            days = emptyMap(),
            modifier = Modifier.padding(TitanTheme.spacing.screen),
        )
    }
}
