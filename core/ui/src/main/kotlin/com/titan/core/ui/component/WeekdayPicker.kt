package com.titan.core.ui.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import com.titan.core.domain.model.ThemePreference
import com.titan.core.ui.format.firstDayOfWeek
import com.titan.core.ui.format.formattingLocale
import com.titan.core.ui.format.weekdayInitial
import com.titan.core.ui.theme.HAIRLINE_WIDTH
import com.titan.core.ui.theme.MIN_TOUCH_TARGET
import com.titan.core.ui.theme.TitanTheme
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

/**
 * The seven days of the week, as a row of cells that are each on or off.
 *
 * @param selected the days that are on.
 * @param onToggle a day was tapped, with what it should become.
 * @param enabled false leaves the row readable and inert.
 */
@Composable
fun WeekdayPicker(
    selected: Set<DayOfWeek>,
    onToggle: (DayOfWeek, Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val locale = formattingLocale()
    val week = remember(locale) { weekFrom(firstDayOfWeek(locale)) }
    val gap = TitanTheme.spacing.sm

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        val singleLine = maxWidth >= MIN_TOUCH_TARGET * DAYS_PER_WEEK + gap * (DAYS_PER_WEEK - 1)
        val perLine = if (singleLine) DAYS_PER_WEEK else WRAPPED_DAYS_PER_LINE

        Column(verticalArrangement = Arrangement.spacedBy(gap)) {
            week.chunked(perLine).forEach { line ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(gap),
                ) {
                    line.forEach { day ->
                        WeekdayCell(
                            day = day,
                            locale = locale,
                            isSelected = day in selected,
                            enabled = enabled,
                            onToggle = { onToggle(day, it) },
                        )
                    }
                    repeat(perLine - line.size) { Spacer(modifier = Modifier.weight(1f)) }
                }
            }
        }
    }
}

/** One day. */
@Composable
private fun RowScope.WeekdayCell(
    day: DayOfWeek,
    locale: Locale,
    isSelected: Boolean,
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    val spoken = day.getDisplayName(TextStyle.FULL, locale)

    Surface(
        modifier = Modifier
            .weight(1f)
            .heightIn(min = MIN_TOUCH_TARGET)
            .toggleable(
                value = isSelected,
                enabled = enabled,
                role = Role.Checkbox,
                onValueChange = onToggle,
            )
            .semantics { contentDescription = spoken },
        shape = MaterialTheme.shapes.small,
        color = if (isSelected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        contentColor = if (isSelected) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        border = BorderStroke(
            width = HAIRLINE_WIDTH,
            color = if (isSelected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            },
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = weekdayInitial(day, locale),
                style = TitanTheme.typography.eyebrow,
                modifier = Modifier.padding(TitanTheme.spacing.md),
            )
        }
    }
}

/** The seven days in order, starting from [start]. */
private fun weekFrom(start: DayOfWeek): List<DayOfWeek> =
    (0 until DAYS_PER_WEEK).map { offset -> start.plus(offset.toLong()) }

private const val DAYS_PER_WEEK = 7

/** How many days a wrapped line holds. */
private const val WRAPPED_DAYS_PER_LINE = 4

// Previews

@Preview(name = "Weekday picker", widthDp = 360)
@Composable
fun WeekdayPickerPreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        WeekdayPickerCatalogue()
    }
}

@Preview(name = "Weekday picker, dark", widthDp = 360)
@Composable
fun WeekdayPickerDarkPreview() {
    TitanTheme(theme = ThemePreference.DARK) {
        WeekdayPickerCatalogue()
    }
}

/** The one line the row keeps where it has the room. */
@Preview(name = "Weekday picker, wide", widthDp = 480)
@Composable
fun WeekdayPickerWidePreview() {
    TitanTheme(theme = ThemePreference.LIGHT) {
        Column(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background)
                .padding(TitanTheme.spacing.screen),
        ) {
            WeekdayPicker(
                selected = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
                onToggle = { _, _ -> },
            )
        }
    }
}

@Composable
private fun WeekdayPickerCatalogue() {
    Column(
        modifier = Modifier
            .background(MaterialTheme.colorScheme.background)
            .padding(TitanTheme.spacing.screen),
        verticalArrangement = Arrangement.spacedBy(TitanTheme.spacing.section),
    ) {
        WeekdayPicker(
            selected = setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY),
            onToggle = { _, _ -> },
        )
        WeekdayPicker(selected = DayOfWeek.entries.toSet(), onToggle = { _, _ -> })
        WeekdayPicker(selected = emptySet(), onToggle = { _, _ -> }, enabled = false)
    }
}
