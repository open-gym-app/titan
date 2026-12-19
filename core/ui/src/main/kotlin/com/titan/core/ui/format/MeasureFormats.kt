package com.titan.core.ui.format

import android.icu.text.MeasureFormat
import android.icu.text.MeasureFormat.FormatWidth
import android.icu.util.Measure
import android.icu.util.MeasureUnit
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * [value] of [unit], as one string in the formatting locale: `20 kg`, `44.09 lb`, `5,2 km`.
 *
 * @param maxFractionDigits as [formatNumber] — the value is rounded to it, not truncated.
 * @param grouping whether to separate thousands.
 */
internal fun formatMeasure(
    value: Double,
    unit: MeasureUnit,
    maxFractionDigits: Int,
    grouping: Boolean = false,
): String =
    measureFormat(FormatWidth.SHORT, maxFractionDigits, grouping)
        .format(Measure(value.withoutNegativeZero(maxFractionDigits), unit))

/** A whole [value] of [unit], as one string in the formatting locale: `100 m`, `100 yd`. */
internal fun formatWholeMeasure(
    value: Long,
    unit: MeasureUnit,
): String = measureFormat(FormatWidth.SHORT, maxFractionDigits = 0).format(Measure(value, unit))

/** What [unit] is called next to a number, with no number in front of it: `kg`, `lb`, `cm`, `po`. */
internal fun unitSymbol(unit: MeasureUnit): String =
    unitSymbols.getOrPut(formattingLocale() to unit) {
        val figure = numberFormat(maxFractionDigits = 0).format(SYMBOL_SAMPLE)

        measureFormat(FormatWidth.SHORT, maxFractionDigits = 0)
            .format(Measure(SYMBOL_SAMPLE, unit))
            .replaceFirst(figure, "")
            .trim { it.isWhitespace() || it.category == CharCategory.SPACE_SEPARATOR }
    }

/** The symbol each unit resolves to, per locale. */
private val unitSymbols = ConcurrentHashMap<Pair<Locale, MeasureUnit>, String>()

/** The number [unitSymbol] formats and then removes. */
private const val SYMBOL_SAMPLE = 1

/** A duration as its fields with their units: `52m`, `1h 5m`, `32h`. */
internal fun formatDurationMeasures(vararg measures: Measure): String =
    measureFormat(FormatWidth.NARROW, maxFractionDigits = 0).formatMeasures(*measures)

/** One [MeasureFormat] per configuration per locale per thread. */
private fun measureFormat(
    width: FormatWidth,
    maxFractionDigits: Int,
    grouping: Boolean = false,
): MeasureFormat {
    val locale = formattingLocale()
    return measureFormats.perThread().getOrPut(MeasureFormatKey(locale, width, maxFractionDigits, grouping)) {
        MeasureFormat.getInstance(locale, width, numberFormat(maxFractionDigits, grouping))
    }
}

private data class MeasureFormatKey(
    val locale: Locale,
    val width: FormatWidth,
    val maxFractionDigits: Int,
    val grouping: Boolean,
)

private val measureFormats = ThreadLocal<MutableMap<MeasureFormatKey, MeasureFormat>>()
