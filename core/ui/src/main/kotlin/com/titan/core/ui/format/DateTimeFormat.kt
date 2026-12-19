package com.titan.core.ui.format

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.chrono.IsoChronology
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import android.icu.text.DateFormat as IcuDateFormat
import android.icu.util.TimeZone as IcuTimeZone

/**
 * The day a session happened, with its weekday: `Tue, Apr 28, 2026`, `mar.
 *
 * @param zone the zone to read the instant in.
 * @param locale the locale to render in.
 */
fun formatSessionDate(
    epochMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = formattingLocale(),
): String = formatSessionDate(localDateOf(epochMillis, zone), locale)

/** The same date, for a caller that already has a [LocalDate]. */
fun formatSessionDate(
    date: LocalDate,
    locale: Locale = formattingLocale(),
): String = date.formatWithSkeleton(WEEKDAY_DATE_SKELETON, locale)

/** The time of day something happened, as the device's clock writes it, without seconds. */
fun formatTimeOfDay(
    epochMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = formattingLocale(),
): String = localizedTimeFormatter(locale).format(Instant.ofEpochMilli(epochMillis).atZone(zone))

/** The month a calendar page is showing: `April 2026`, `avril 2026`. */
fun formatMonthAndYear(
    month: YearMonth,
    locale: Locale = formattingLocale(),
): String = month.atDay(1).formatWithSkeleton(MONTH_YEAR_SKELETON, locale)

/** The month a chart's axis marks a stretch with: `Apr`, `avr.`, `4月`. */
fun formatMonthAbbreviation(
    date: LocalDate,
    locale: Locale = formattingLocale(),
): String = date.month.getDisplayName(TextStyle.SHORT_STANDALONE, locale)

/** The day a table's row is dated by: `28 Apr`, `28 avr.`, `4月28日`. */
fun formatDayAndMonth(
    date: LocalDate,
    locale: Locale = formattingLocale(),
): String = date.formatWithSkeleton(DAY_MONTH_SKELETON, locale)

/** The same day, for a caller holding the instant a session was closed out at. */
fun formatDayAndMonth(
    epochMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = formattingLocale(),
): String = formatDayAndMonth(localDateOf(epochMillis, zone), locale)

/** The number in one calendar cell, and on a session row's date rail: `28`, `٢٨`. */
fun formatDayOfMonth(
    date: LocalDate,
    locale: Locale = formattingLocale(),
): String = numberFormatter(DAY_PATTERN, locale).format(date)

/** The short weekday a session row's rail carries under its date: `Mon`, `lun.`. */
fun formatWeekday(
    date: LocalDate,
    locale: Locale = formattingLocale(),
): String = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale)

/** The seven letters across the top of a calendar, starting on the locale's own first day. */
fun weekdayInitials(
    firstDayOfWeek: DayOfWeek,
    locale: Locale = formattingLocale(),
): List<String> =
    (0 until DAYS_PER_WEEK).map { offset ->
        weekdayInitial(firstDayOfWeek.plus(offset.toLong()), locale)
    }

/** One weekday's letter. */
fun weekdayInitial(
    day: DayOfWeek,
    locale: Locale = formattingLocale(),
): String = day.getDisplayName(TextStyle.NARROW, locale)

/** A wall-clock time with no date behind it: `18:00`, `6:00 PM`. */
fun formatTimeOfDay(
    time: LocalTime,
    locale: Locale = formattingLocale(),
): String = localizedTimeFormatter(locale).format(time)

/** Whether [locale] writes the time on a 24-hour clock. */
internal fun is24HourClock(locale: Locale = formattingLocale()): Boolean {
    val pattern = DateTimeFormatterBuilder.getLocalizedDateTimePattern(
        null,
        FormatStyle.SHORT,
        IsoChronology.INSTANCE,
        locale,
    )
    return TWELVE_HOUR_FIELDS.none(pattern::contains)
}

/** The pattern letters that mean a clock face runs to twelve. */
private val TWELVE_HOUR_FIELDS = listOf('a', 'h', 'K')

/** The first day of the week [locale] writes a calendar from. */
fun firstDayOfWeek(locale: Locale = formattingLocale()): DayOfWeek = WeekFields.of(locale).firstDayOfWeek

/** The day this instant falls on, in [zone]. */
fun localDateOf(
    epochMillis: Long,
    zone: ZoneId = ZoneId.systemDefault(),
): LocalDate = Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

private const val DAYS_PER_WEEK = 7

/** [this] through the localized pattern CLDR picks for [skeleton]. */
private fun LocalDate.formatWithSkeleton(
    skeleton: String,
    locale: Locale,
): String = skeletonFormatter(skeleton, locale).format(Date.from(atStartOfDay(ZoneOffset.UTC).toInstant()))

/** One ICU formatter per skeleton per locale per thread. */
private val skeletonFormatters = ThreadLocal<MutableMap<Pair<String, Locale>, IcuDateFormat>>()

private fun skeletonFormatter(
    skeleton: String,
    locale: Locale,
): IcuDateFormat =
    skeletonFormatters.perThread().getOrPut(skeleton to locale) {
        IcuDateFormat.getInstanceForSkeleton(skeleton, locale).apply { timeZone = IcuTimeZone.GMT_ZONE }
    }

/** Abbreviated weekday, day, abbreviated month, year. */
private const val WEEKDAY_DATE_SKELETON = "EEEdMMMy"

/** Standalone full month and year, no day. */
private const val MONTH_YEAR_SKELETON = "LLLLy"

/** Day and abbreviated month, no year. */
private const val DAY_MONTH_SKELETON = "dMMM"

/** A formatter for a bare number, in the locale's own numerals. */
private fun numberFormatter(
    pattern: String,
    locale: Locale,
): DateTimeFormatter =
    numberFormatters.getOrPut(pattern to locale) {
        DateTimeFormatter.ofPattern(pattern, locale).withDecimalStyle(DecimalStyle.of(locale))
    }

/** The localized SHORT time, in the locale's own numerals. */
private fun localizedTimeFormatter(locale: Locale): DateTimeFormatter =
    localizedTimeFormatters.getOrPut(locale) {
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT)
            .withLocale(locale)
            .withDecimalStyle(DecimalStyle.of(locale))
    }

private val numberFormatters = ConcurrentHashMap<Pair<String, Locale>, DateTimeFormatter>()
private val localizedTimeFormatters = ConcurrentHashMap<Locale, DateTimeFormatter>()

private const val DAY_PATTERN = "d"
