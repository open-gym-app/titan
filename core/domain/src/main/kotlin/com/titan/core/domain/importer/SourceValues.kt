package com.titan.core.domain.importer

import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeFormatterBuilder
import java.time.format.ResolverStyle
import java.time.temporal.ChronoField
import java.time.temporal.TemporalQuery
import java.util.Locale
import kotlin.math.roundToLong

/**
 * Reads the values every export writes as text — numbers, elapsed times, timestamps, notes — the same way for every
 * source. Each returns null for a blank cell and for text it cannot read, and a parser decides what an unreadable cell
 * costs.
 */
object SourceValues {

    private val PLAIN_NUMBER = Regex("[+-]?(?:\\d+(?:[.,]\\d*)?|[.,]\\d+)")
    private val GROUPED_WITH_COMMAS = Regex("[+-]?\\d{1,3}(?:,\\d{3})+(?:\\.\\d+)?")
    private val GROUPED_WITH_POINTS = Regex("[+-]?\\d{1,3}(?:\\.\\d{3})+(?:,\\d+)?")

    private val CLOCK = Regex("(\\d{1,9}):([0-5]\\d)(?::([0-5]\\d))?")
    private val SPELLED_OUT = Regex(
        "(?:(\\d{1,9})\\s*(?:hours|hour|hrs|hr|h))?\\s*" +
            "(?:(\\d{1,9})\\s*(?:minutes|minute|mins|min|m))?\\s*" +
            "(?:(\\d{1,9})\\s*(?:seconds|second|secs|sec|s))?",
        RegexOption.IGNORE_CASE,
    )

    private val YEAR_FIRST_DATE = Regex(
        "(?<year>\\d{4})(?<separator>[-/])(?<month>\\d{1,2})\\k<separator>(?<day>\\d{1,2})",
    )

    /** A date with its year last, `02/05/17` or `02.05.2017`: which of the first two is the day varies. */
    private val YEAR_LAST_DATE = Regex(
        "(?<first>\\d{1,2})(?<separator>[-/.])(?<second>\\d{1,2})\\k<separator>(?<year>\\d{4}|\\d{2})",
    )

    /**
     * A clock, seconds optional, with whatever word a 12-hour one has before it, or after it — where the word may have
     * a space inside it (`p.
     */
    private val TIME_OF_DAY = Regex(
        "(?<before>\\S*?) ?(?<hour>\\d{1,2}):(?<minute>\\d{2})(?::(?<second>\\d{2}))? ?(?<after>.*)",
    )

    /** The spaces a formatter puts in a time: ordinary, no-break, and the narrow one before `PM`. */
    private val SPACES = Regex("[\\s\\u00A0\\u202F\\u2009]+")

    /**
     * The words a formatter puts beside a 12-hour time, to the hours each adds once twelve o'clock has been read as
     * zero: none for a morning, twelve for the rest.
     */
    private val DAY_PERIODS: Map<String, Int> = mapOf(
        "am" to 0,
        "pm" to HALF_DAY,
        "오전" to 0,
        "오후" to HALF_DAY,
        "凌晨" to 0,
        "清晨" to 0,
        "早上" to 0,
        "上午" to 0,
        "中午" to HALF_DAY,
        "下午" to HALF_DAY,
        "晚上" to HALF_DAY,
    )

    private val OFFSET_DATE_TIME = TemporalQuery(OffsetDateTime::from)
    private val LOCAL_DATE_TIME = TemporalQuery(LocalDateTime::from)

    private const val SECONDS_PER_MINUTE = 60L
    private const val SECONDS_PER_HOUR = 3_600L
    private const val MILLIS_PER_SECOND = 1_000L
    private const val HALF_DAY = 12
    private const val MONTHS_PER_YEAR = 12
    private const val LAST_DAY_OF_ANY_MONTH = 31

    /** The century a two-digit year is in: no tracker this reads existed before 2000. */
    private const val TWO_DIGIT_YEAR_BASE = 2000

    /**
     * Wall-clock date and time, `2024-03-02 18:04:11`: a space or a `T` between the two, seconds and a fraction of one
     * optional, and an offset optional too, for the sources that write one.
     */
    private val TIMESTAMP: DateTimeFormatter = DateTimeFormatterBuilder()
        .parseCaseInsensitive()
        .append(DateTimeFormatter.ISO_LOCAL_DATE)
        .optionalStart()
        .appendLiteral('T')
        .optionalEnd()
        .optionalStart()
        .appendLiteral(' ')
        .optionalEnd()
        .appendValue(ChronoField.HOUR_OF_DAY, 2)
        .appendLiteral(':')
        .appendValue(ChronoField.MINUTE_OF_HOUR, 2)
        .optionalStart()
        .appendLiteral(':')
        .appendValue(ChronoField.SECOND_OF_MINUTE, 2)
        .optionalStart()
        .appendFraction(ChronoField.NANO_OF_SECOND, 0, 9, true)
        .optionalEnd()
        .optionalEnd()
        .optionalStart()
        .appendLiteral(' ')
        .optionalEnd()
        .optionalStart()
        .appendOffset("+HHMM", "Z")
        .optionalEnd()
        .optionalStart()
        .appendOffsetId()
        .optionalEnd()
        .toFormatter(Locale.ROOT)
        .withResolverStyle(ResolverStyle.STRICT)

    /** [text] as a number, written with a decimal point or a decimal comma, with or without thousands separators. */
    fun decimal(text: String?): Double? {
        val trimmed = text?.trim().orEmpty()
        val canonical = when {
            trimmed.isEmpty() -> return null
            PLAIN_NUMBER.matches(trimmed) -> trimmed.replace(',', '.')
            GROUPED_WITH_COMMAS.matches(trimmed) -> trimmed.replace(",", "")
            GROUPED_WITH_POINTS.matches(trimmed) -> trimmed.replace(".", "").replace(',', '.')
            else -> return null
        }
        return canonical.toDoubleOrNull()?.takeIf(Double::isFinite)
    }

    /** Whether [text] is there and is not a number [decimal] reads: a cell that was filled in with something else. */
    fun isUnreadableDecimal(text: String?): Boolean = isUnread(text, decimal(text))

    /**
     * Whether a cell held [cell] — its text, or what a parser made of the text first — and it did not read as a
     * [value]: a figure that was filled in with something else.
     */
    fun isUnread(
        cell: Any?,
        value: Any?,
    ): Boolean = cell != null && value == null

    /** [text] as an elapsed time, in whole seconds. */
    fun elapsedSeconds(text: String?): Long? {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return decimal(trimmed)?.roundToLong()
            ?: CLOCK.matchEntire(trimmed)?.let(::clockSeconds)
            ?: SPELLED_OUT.matchEntire(trimmed)?.let(::spelledSeconds)
    }

    /** `1:02:03` as hours, minutes and seconds; `2:30` as minutes and seconds. */
    private fun clockSeconds(clock: MatchResult): Long {
        val (first, second, third) = clock.destructured
        return if (third.isEmpty()) {
            first.toLong() * SECONDS_PER_MINUTE + second.toLong()
        } else {
            first.toLong() * SECONDS_PER_HOUR + second.toLong() * SECONDS_PER_MINUTE + third.toLong()
        }
    }

    /** `1h 5m 30s`, each unit optional. */
    private fun spelledSeconds(spelled: MatchResult): Long {
        val (hours, minutes, seconds) = spelled.destructured
        return hours.toLongOrZero() * SECONDS_PER_HOUR + minutes.toLongOrZero() * SECONDS_PER_MINUTE +
            seconds.toLongOrZero()
    }

    /**
     * [text] as an instant, in epoch milliseconds: read in [zone] when it is wall-clock time, as most exports write it,
     * and at its own offset when it carries one.
     */
    fun localTimestamp(
        text: String?,
        zone: ZoneId,
    ): Long? {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return try {
            when (val parsed = TIMESTAMP.parseBest(trimmed, OFFSET_DATE_TIME, LOCAL_DATE_TIME)) {
                is OffsetDateTime -> parsed.toInstant().toEpochMilli()
                else -> (parsed as LocalDateTime).atZone(zone).toInstant().toEpochMilli()
            }
        } catch (_: DateTimeException) {
            null
        } catch (_: ArithmeticException) {
            null
        }
    }

    /**
     * [text] as a calendar date: year first, `2024-03-02` or `2024/03/02`, or — when [order] says which of the other
     * two is the day — year last, `02/03/2024`, `02.03.24`, with a two-digit year in the 2000s.
     */
    fun calendarDate(
        text: String?,
        order: DayMonthOrder? = null,
    ): LocalDate? {
        val trimmed = text?.trim().orEmpty()
        val yearFirst = YEAR_FIRST_DATE.matchEntire(trimmed)?.groups
        val yearLast = YEAR_LAST_DATE.matchEntire(trimmed)?.groups?.takeIf { order != null }
        fun MatchGroupCollection.part(name: String): Int = checkNotNull(this[name]).value.toInt()
        return try {
            when {
                yearFirst != null -> LocalDate.of(
                    yearFirst.part("year"),
                    yearFirst.part("month"),
                    yearFirst.part("day"),
                )

                yearLast != null -> {
                    val written = checkNotNull(yearLast["year"]).value
                    val year = written.toInt() + if (written.length == 2) TWO_DIGIT_YEAR_BASE else 0
                    val (day, month) = when (order) {
                        DayMonthOrder.MONTH_FIRST -> yearLast.part("second") to yearLast.part("first")
                        else -> yearLast.part("first") to yearLast.part("second")
                    }
                    LocalDate.of(year, month, day)
                }

                else -> null
            }
        } catch (_: DateTimeException) {
            null
        }
    }

    /**
     * Which of the first two numbers is the day in [dates]' year-last dates: day first when one starts with a number
     * above 12, month first when one has it second. Null when no date says, or when they disagree.
     */
    fun dayMonthOrder(dates: Iterable<String?>): DayMonthOrder? {
        var dayFirst = false
        var monthFirst = false
        dates.forEach { text ->
            val date = text?.trim().orEmpty().substringBefore(' ')
            val groups = YEAR_LAST_DATE.matchEntire(date)?.groups ?: return@forEach
            val first = checkNotNull(groups["first"]).value.toInt()
            val second = checkNotNull(groups["second"]).value.toInt()
            if (first in MONTHS_PER_YEAR + 1..LAST_DAY_OF_ANY_MONTH && second in 1..MONTHS_PER_YEAR) dayFirst = true
            if (second in MONTHS_PER_YEAR + 1..LAST_DAY_OF_ANY_MONTH && first in 1..MONTHS_PER_YEAR) monthFirst = true
        }
        return when {
            dayFirst == monthFirst -> null
            dayFirst -> DayMonthOrder.DAY_FIRST
            else -> DayMonthOrder.MONTH_FIRST
        }
    }

    /**
     * [text] as a time of day: a 24-hour clock with or without seconds, or a 12-hour one with one word for the part of
     * the day before or after it. Null for anything else.
     */
    fun timeOfDay(text: String?): LocalTime? {
        val cleaned = text.orEmpty().replace(SPACES, " ").trim()
        val groups = TIME_OF_DAY.matchEntire(cleaned)?.groups ?: return null
        fun group(name: String): String = groups[name]?.value.orEmpty()
        val periods = listOf(group("before"), group("after")).filter(String::isNotEmpty)
        val hour = group("hour").toInt()
        val hourOfDay = when {
            periods.isEmpty() -> hour

            periods.size > 1 || hour !in 1..HALF_DAY -> null

            else -> DAY_PERIODS[periods.single().lowercase(Locale.ROOT).filterNot { it == '.' || it == ' ' }]
                ?.let { shift -> hour % HALF_DAY + shift }
        }
        return hourOfDay?.let {
            try {
                LocalTime.of(it, group("minute").toInt(), group("second").ifEmpty { "0" }.toInt())
            } catch (_: DateTimeException) {
                null
            }
        }
    }

    /**
     * [date], read as [calendarDate] reads it, at the [time] of day [timeOfDay] reads, in [zone], in epoch
     * milliseconds; null when either does not read.
     */
    fun localDateAt(
        date: String?,
        time: String?,
        zone: ZoneId,
        order: DayMonthOrder? = null,
    ): Long? {
        val day = calendarDate(date, order) ?: return null
        val clock = timeOfDay(time) ?: return null
        return day.atTime(clock).atZone(zone).toInstant().toEpochMilli()
    }

    /**
     * [text], a date and a time of day in one cell, as an instant in epoch milliseconds. Null for a date on its own,
     * and for anything else.
     */
    fun localDateTime(
        text: String?,
        zone: ZoneId,
        order: DayMonthOrder? = null,
    ): Long? {
        localTimestamp(text, zone)?.let { return it }
        val trimmed = text?.trim().orEmpty()
        val space = trimmed.indexOf(' ')
        if (space < 0) return null
        return localDateAt(trimmed.substring(0, space), trimmed.substring(space + 1), zone, order)
    }

    /**
     * [text], a calendar date with no time of day, as the instant a workout logged on it is taken to have started: noon
     * on that day in [zone], in epoch milliseconds.
     */
    fun localDateAtNoon(
        text: String?,
        zone: ZoneId,
        order: DayMonthOrder? = null,
    ): Long? = calendarDate(text, order)?.atTime(LocalTime.NOON)?.atZone(zone)?.toInstant()?.toEpochMilli()

    /** [text], a whole number of seconds. */
    fun epochSeconds(text: String?): Long? {
        val seconds = text?.trim()?.toLongOrNull()?.takeIf { it > 0L } ?: return null
        return if (seconds > Long.MAX_VALUE / MILLIS_PER_SECOND) null else seconds * MILLIS_PER_SECOND
    }

    /** [text] as a note, with every line break as `\n`, trimmed, or null when nothing is left. */
    fun note(text: String?): String? =
        text?.replace("\\n", "\n")
            ?.replace("\r\n", "\n")
            ?.replace('\r', '\n')
            ?.trim()
            ?.takeIf(String::isNotEmpty)

    private fun String.toLongOrZero(): Long = if (isEmpty()) 0L else toLong()
}

/** Which of a year-last date's first two numbers is the day. */
enum class DayMonthOrder {
    /** `25/12/2023`, as most of the world writes it. */
    DAY_FIRST,

    /** `12/25/2023`, as the United States writes it. */
    MONTH_FIRST,
}
