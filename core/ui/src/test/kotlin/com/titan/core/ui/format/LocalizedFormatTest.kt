package com.titan.core.ui.format

import com.titan.core.domain.model.UnitSystem
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.time.LocalDate
import java.time.YearMonth
import java.util.Locale
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** Every formatter, in all three locales the app ships in. */
@RunWith(RobolectricTestRunner::class)
class LocalizedFormatTest {

    /** 2026-04-28, a Tuesday — the same day `DateTimeFormatTest` pins. */
    private val date = LocalDate.of(2026, 4, 28)

    private val expectations = listOf(
        Expected(
            locale = Locale.US,
            weight = "20 kg",
            convertedWeight = "44.09 lb",
            bareValue = "22.5",
            tapeUnit = "in",
            circumference = "40.2 in",
            distance = "5.2 km",
            volume = "4,820 kg",
            count = "2,140",
            sessionLength = "52m",
            longSessionLength = "1h 3m",
            sessionDate = "Tue, Apr 28, 2026",
            monthAndYear = "April 2026",
            dayAndMonth = "Apr 28",
        ),
        Expected(
            locale = Locale.FRANCE,
            weight = "20\u202Fkg",
            convertedWeight = "44,09\u202Flb",
            bareValue = "22,5",
            tapeUnit = "po",
            circumference = "40,2\u202Fpo",
            distance = "5,2\u202Fkm",
            volume = "4\u202F820\u202Fkg",
            count = "2\u202F140",
            sessionLength = "52min",
            longSessionLength = "1h 3min",
            sessionDate = "mar. 28 avr. 2026",
            monthAndYear = "avril 2026",
            dayAndMonth = "28 avr.",
        ),
        Expected(
            locale = Locale.forLanguageTag("pt-BR"),
            weight = "20 kg",
            convertedWeight = "44,09 lb",
            bareValue = "22,5",
            tapeUnit = "pol.",
            circumference = "40,2 pol.",
            distance = "5,2 km",
            volume = "4.820 kg",
            count = "2.140",
            sessionLength = "52 min",
            longSessionLength = "1 h 3 min",
            sessionDate = "ter., 28 de abr. de 2026",
            monthAndYear = "abril de 2026",
            dayAndMonth = "28 de abr.",
        ),
    )

    @Test
    fun `a weight carries the locale's own decimal separator and unit`() =
        forEachLocale { expected ->
            assertEquals(expected.weight, formatWeight(20_000_000, UnitSystem.METRIC))
            assertEquals(expected.convertedWeight, formatWeight(20_000_000, UnitSystem.IMPERIAL))
            assertEquals(expected.bareValue, formatWeightValue(22_500_000, UnitSystem.METRIC))
        }

    @Test
    fun `a tape unit is translated, because an inch is not a symbol`() =
        forEachLocale { expected ->
            assertEquals("kg", UnitSystem.METRIC.weightSuffix)
            assertEquals(expected.tapeUnit, UnitSystem.IMPERIAL.lengthSuffix)
            assertEquals(expected.circumference, formatLength(1_020, UnitSystem.IMPERIAL))
        }

    @Test
    fun `a distance keeps its unit and moves its separator`() =
        forEachLocale { expected ->
            assertEquals(expected.distance, formatDistance(520_000, UnitSystem.METRIC))
            assertEquals("m", DistanceUnit.METRE.suffix)
        }

    @Test
    fun `a grouped figure groups the way the locale does`() =
        forEachLocale { expected ->
            assertEquals(expected.volume, formatVolume(4_820_000_000, UnitSystem.METRIC))
            assertEquals(expected.count, formatCount(2_140))
        }

    @Test
    fun `a duration's unit letters are words in some languages`() =
        forEachLocale { expected ->
            assertEquals(expected.sessionLength, (52.minutes + 14.seconds).formatAsLength())
            assertEquals(expected.longSessionLength, (1.hours + 3.minutes).formatAsLength())
        }

    @Test
    fun `a date is assembled by the locale rather than by this package`() =
        forEachLocale { expected ->
            assertEquals(expected.sessionDate, formatSessionDate(date))
            assertEquals(expected.monthAndYear, formatMonthAndYear(YearMonth.of(2026, 4)))
            assertEquals(expected.dayAndMonth, formatDayAndMonth(date))
        }

    @Test
    fun `a weight typed back in the locale it was written in round-trips`() =
        forEachLocale { _ ->
            val seeded = formatWeightValue(22_500_000, UnitSystem.METRIC)

            assertEquals(22_500_000L, parseWeightMilligrams(seeded, UnitSystem.METRIC))
        }

    /** Runs [block] once per locale, with that locale's expectations and as the default. */
    private fun forEachLocale(block: (Expected) -> Unit) {
        assertEquals("every shipping locale needs a row", FORMATTING_LOCALES, expectations.map { it.locale })
        expectations.forEach { expected -> withLocale(expected.locale) { block(expected) } }
    }

    /** What one locale writes each quantity as. */
    private data class Expected(
        val locale: Locale,
        val weight: String,
        val convertedWeight: String,
        val bareValue: String,
        val tapeUnit: String,
        val circumference: String,
        val distance: String,
        val volume: String,
        val count: String,
        val sessionLength: String,
        val longSessionLength: String,
        val sessionDate: String,
        val monthAndYear: String,
        val dayAndMonth: String,
    )
}
