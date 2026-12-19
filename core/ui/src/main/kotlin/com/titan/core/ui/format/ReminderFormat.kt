package com.titan.core.ui.format

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.res.stringResource
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.ui.R
import java.time.DayOfWeek
import java.util.Locale

/** Which days, in three or four characters: `MWF`, `Every day`, `Weekdays`. */
@Composable
@ReadOnlyComposable
fun formatReminderDays(days: Set<DayOfWeek>): String =
    when {
        days.isEmpty() -> stringResource(R.string.reminder_days_none)
        days.size == DAYS_PER_WEEK -> stringResource(R.string.reminder_days_every)
        days == WEEKDAYS -> stringResource(R.string.reminder_days_weekdays)
        days == WEEKEND -> stringResource(R.string.reminder_days_weekend)
        else -> reminderDayInitials(days)
    }

/** The whole schedule on one line: `MWF · 18:00`. */
@Composable
@ReadOnlyComposable
fun formatReminderSchedule(reminders: ReminderPreferences): String =
    when {
        reminders.isSchedulable ->
            stringResource(
                R.string.reminder_schedule,
                formatReminderDays(reminders.days),
                formatTimeOfDay(reminders.timeOfDay),
            )

        else -> formatReminderDays(reminders.days)
    }

/** The chosen days as their initials, in calendar order: `MWF`. */
fun reminderDayInitials(
    days: Set<DayOfWeek>,
    locale: Locale = formattingLocale(),
): String =
    ReminderPreferences(days = days)
        .daysFrom(firstDayOfWeek(locale))
        .joinToString(separator = "") { weekdayInitial(it, locale) }

private const val DAYS_PER_WEEK = 7

/** Monday to Friday, as the set the phrase names. */
private val WEEKDAYS: Set<DayOfWeek> = setOf(
    DayOfWeek.MONDAY,
    DayOfWeek.TUESDAY,
    DayOfWeek.WEDNESDAY,
    DayOfWeek.THURSDAY,
    DayOfWeek.FRIDAY,
)

/** Saturday and Sunday. */
private val WEEKEND: Set<DayOfWeek> = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
