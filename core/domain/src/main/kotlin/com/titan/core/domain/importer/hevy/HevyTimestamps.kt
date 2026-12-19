package com.titan.core.domain.importer.hevy

import com.titan.core.domain.importer.SourceValues
import java.text.Normalizer
import java.time.DateTimeException
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.util.Locale

/** Reads the dates Hevy writes in its exports, in whichever language the user had chosen. */
internal object HevyTimestamps {

    /**
     * [text] as an instant, in epoch milliseconds, read as wall-clock time in [zone]; null when it is blank or is not a
     * date in any shape Hevy writes.
     */
    fun parse(
        text: String?,
        zone: ZoneId,
    ): Long? {
        val cleaned = Normalizer.normalize(text.orEmpty(), Normalizer.Form.NFC)
            .replace(SPACES, " ")
            .trim()
        if (cleaned.isEmpty()) return null
        return localDateTime(cleaned)?.let {
            try {
                it.atZone(zone).toInstant().toEpochMilli()
            } catch (_: DateTimeException) {
                null
            }
        } ?: SourceValues.localTimestamp(cleaned, zone)
    }

    /** [text] as a date and time in one of [SHAPES], or null when it is in none or is no date. */
    private fun localDateTime(text: String): LocalDateTime? {
        val (shape, match) = SHAPES.firstNotNullOfOrNull { shape -> shape.regex.matchEntire(text)?.let { shape to it } }
            ?: return null
        val groups = match.groups
        val month = if (shape.monthIsWord) MONTHS[monthKey(groups.text(WORD))] else groups.text(MONTH).toIntOrNull()
        val time = SourceValues.timeOfDay(groups.text(TIME_OF_DAY))
        return if (month == null || time == null) {
            null
        } else {
            try {
                LocalDateTime.of(LocalDate.of(groups.text(YEAR).toInt(), month, groups.text(DAY).toInt()), time)
            } catch (_: DateTimeException) {
                null
            }
        }
    }

    /** What the group called [name] matched, or nothing when it took no part in the match. */
    private fun MatchGroupCollection.text(name: String): String = this[name]?.value.orEmpty()

    /**
     * One shape a date comes in, ending in the time of day.
     *
     * @property monthIsWord whether the month is the group called [WORD], looked up in [MONTHS].
     */
    private class DateShape(
        pattern: String,
        val monthIsWord: Boolean,
    ) {
        val regex = Regex(pattern)
    }

    /** A month word as [MONTHS] keys it: lower case, without the full stop or `॰` abbreviating it. */
    private fun monthKey(word: String): String = word.lowercase(Locale.ROOT).trimEnd('.', '॰')

    /** The spaces a formatter puts in a date: ordinary, no-break, and the narrow one before `PM`. */
    private val SPACES = Regex("[\\s\\u00A0\\u202F\\u2009]+")

    private const val DAY = "day"
    private const val MONTH = "month"
    private const val WORD = "word"
    private const val YEAR = "year"
    private const val TIME_OF_DAY = "time"

    /** The shapes Hevy's dates come in, each ending in the time of day, tried in order. */
    private val SHAPES = listOf(
        DateShape(
            "(?<$DAY>\\d{1,2})\\.? (?:de |d['’])?(?<$WORD>[^\\s\\d,][^\\s,]*|\\d{1,2}[月월]) (?:de )?" +
                "(?<$YEAR>\\d{4})(?: г\\.?)?,? (?<$TIME_OF_DAY>.+)",
            monthIsWord = true,
        ),
        DateShape(
            "(?<$WORD>[^\\s\\d,]+) (?<$DAY>\\d{1,2}),? (?<$YEAR>\\d{4}),? (?<$TIME_OF_DAY>.+)",
            monthIsWord = true,
        ),
        DateShape(
            "(?<$YEAR>\\d{4}) ?[-./年] ?(?<$MONTH>\\d{1,2}) ?[-./月] ?(?<$DAY>\\d{1,2})[.日]?,? ?" +
                "(?<$TIME_OF_DAY>.+)",
            monthIsWord = false,
        ),
        DateShape(
            "(?<$DAY>\\d{1,2})\\.(?<$MONTH>\\d{1,2})\\.(?<$YEAR>\\d{4}),? (?<$TIME_OF_DAY>.+)",
            monthIsWord = false,
        ),
    )

    /**
     * Every month word Hevy's app and website are known to write, in all of their languages, as [monthKey] reduces it,
     * to the month's number.
     */
    private val MONTHS: Map<String, Int> = buildMap {
        fun months(vararg words: String) {
            words.forEachIndexed { index, word ->
                word.split('|').forEach { spelling ->
                    val previous = put(Normalizer.normalize(spelling, Normalizer.Form.NFC), index + 1)
                    check(previous == null || previous == index + 1) { "\"$spelling\" is two months" }
                }
            }
        }
        months("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep|sept", "oct", "nov", "dec")
        // German.
        months("jan", "feb", "märz|mär", "apr", "mai", "juni|jun", "juli|jul", "aug", "sept|sep", "okt", "nov", "dez")
        // Spanish.
        months("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sept|sep", "oct", "nov", "dic")
        // French.
        months("janv", "févr", "mars", "avr", "mai", "juin", "juil", "août", "sept", "oct", "nov", "déc")
        // Italian.
        months("gen", "feb", "mar", "apr", "mag", "giu", "lug", "ago", "set", "ott", "nov", "dic")
        months("jan", "fev", "mar", "abr", "mai", "jun", "jul", "ago", "set", "out", "nov", "dez")
        // Catalan.
        months("gen", "febr", "març", "abr", "maig", "juny", "jul", "ag", "set", "oct", "nov", "des")
        // Polish.
        months("sty", "lut", "mar", "kwi", "maj", "cze", "lip", "sie", "wrz", "paź", "lis", "gru")
        // Turkish.
        months("oca", "şub", "mar", "nis", "may", "haz", "tem", "ağu", "eyl", "eki", "kas", "ara")
        months(
            "янв", "февр", "мар|март", "апр", "мая|май", "июн|июня|июнь",
            "июл|июля|июль", "авг", "сент", "окт", "нояб", "дек",
        )
        // Arabic.
        months(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر",
        )
        // Hindi.
        months("जन", "फ़र", "मार्च", "अप्रैल|अप्रै", "मई", "जून", "जुल", "अग", "सित", "अक्टू", "नव", "दिस")
        months("1月", "2月", "3月", "4月", "5月", "6月", "7月", "8月", "9月", "10月", "11月", "12月")
        months("1월", "2월", "3월", "4월", "5월", "6월", "7월", "8월", "9월", "10월", "11월", "12월")
    }
}
