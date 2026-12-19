package com.titan.core.ui.format

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

/** Dates and clock times, pinned to a zone and a locale. */
@RunWith(RobolectricTestRunner::class)
class DateTimeFormatTest {

    private val instant = 1_777_367_640_000L
    private val utc = ZoneId.of("UTC")
    private val uk = Locale.UK

    @Test
    fun `a session's day carries its weekday in front of the date`() {
        val formatted = formatSessionDate(instant, zone = utc, locale = uk)

        assertTrue(formatted, formatted.startsWith("Tue"))
        assertTrue(formatted, formatted.contains("28"))
        assertTrue(formatted, formatted.contains("Apr"))
        assertTrue(formatted, formatted.contains("2026"))
    }

    @Test
    fun `the instant is read in the zone it is handed, not in the machine's`() {
        val london = formatSessionDate(instant, zone = ZoneId.of("Europe/London"), locale = uk)
        val honolulu = formatSessionDate(instant, zone = ZoneId.of("Pacific/Honolulu"), locale = uk)

        assertTrue(london, london.startsWith("Tue"))
        assertTrue(honolulu, honolulu.startsWith("Mon"))
    }

    @Test
    fun `the date follows the locale it is handed`() {
        assertNotEquals(
            formatSessionDate(instant, zone = utc, locale = uk),
            formatSessionDate(instant, zone = utc, locale = Locale.FRANCE),
        )
    }

    @Test
    fun `a time of day is the clock reading, to the minute`() {
        assertEquals("09:14", formatTimeOfDay(instant, zone = utc, locale = uk))
    }

    @Test
    fun `a twelve-hour locale gets its meridiem`() {
        val formatted = formatTimeOfDay(instant, zone = utc, locale = Locale.US)

        assertTrue(formatted, formatted.startsWith("9:14"))
        assertTrue(formatted, formatted.contains("AM"))
    }

    @Test
    fun `a time of day is read in the zone it is handed`() {
        assertEquals("11:14", formatTimeOfDay(instant, zone = ZoneId.of("Europe/Paris"), locale = uk))
    }

    @Test
    fun `a time of day draws the same digits as the date beside it`() {
        val egypt = Locale.forLanguageTag("ar-EG")
        val date = formatSessionDate(instant, zone = utc, locale = egypt)
        val time = formatTimeOfDay(instant, zone = utc, locale = egypt)

        assertTrue(date, date.contains("٢٨"))
        assertTrue(time, time.contains("٩:١٤"))
    }

    @Test
    fun `a month heading is the standalone month name and the year`() {
        assertEquals("April 2026", formatMonthAndYear(YearMonth.of(2026, 4), locale = uk))
    }

    @Test
    fun `a month heading follows the locale it is handed`() {
        assertNotEquals(
            formatMonthAndYear(YearMonth.of(2026, 4), locale = uk),
            formatMonthAndYear(YearMonth.of(2026, 4), locale = Locale.FRANCE),
        )
    }

    @Test
    fun `a day number and a weekday are what a session row's rail carries`() {
        val date = LocalDate.of(2026, 4, 28)

        assertEquals("28", formatDayOfMonth(date, locale = uk))
        assertEquals("Tue", formatWeekday(date, locale = uk))
    }

    @Test
    fun `the same date is spelled the same way whether it arrives as an instant or a day`() {
        assertEquals(
            formatSessionDate(instant, zone = utc, locale = uk),
            formatSessionDate(LocalDate.of(2026, 4, 28), locale = uk),
        )
    }

    @Test
    fun `the week starts where the locale says it does`() {
        assertEquals(DayOfWeek.MONDAY, firstDayOfWeek(uk))
        assertEquals(DayOfWeek.SUNDAY, firstDayOfWeek(Locale.US))
    }

    @Test
    fun `the calendar header is seven initials, opening on the day it is given`() {
        val monday = weekdayInitials(DayOfWeek.MONDAY, locale = uk)
        val sunday = weekdayInitials(DayOfWeek.SUNDAY, locale = uk)

        assertEquals(7, monday.size)
        assertEquals(listOf("M", "T", "W", "T", "F", "S", "S"), monday)
        assertEquals(monday.last(), sunday.first())
    }

    @Test
    fun `an instant lands on its day in the zone it is handed`() {
        assertEquals(LocalDate.of(2026, 4, 28), localDateOf(instant, zone = utc))
        assertEquals(
            LocalDate.of(2026, 4, 27),
            localDateOf(instant, zone = ZoneId.of("Pacific/Honolulu")),
        )
    }
}
