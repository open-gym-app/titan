package com.titan.core.ui.format

import android.icu.text.DecimalFormatSymbols
import android.icu.text.NumberFormat
import java.math.BigDecimal
import java.math.RoundingMode
import java.text.ParsePosition
import java.util.Locale
import android.icu.math.BigDecimal as IcuBigDecimal

/**
 * [value] as text in the device's formatting locale.
 *
 * @param maxFractionDigits the most decimals to show.
 * @param grouping whether to separate thousands.
 */
internal fun formatNumber(
    value: Double,
    maxFractionDigits: Int,
    grouping: Boolean = false,
): String = numberFormat(maxFractionDigits, grouping).format(value.withoutNegativeZero(maxFractionDigits))

/**
 * A fixed-point figure — [unscaled] with [scale] digits after the point — as text in the device's formatting locale,
 * with exactly [scale] decimals: `300` at scale 1 is `30.0`, or `30,0`.
 */
internal fun formatDecimal(
    unscaled: Long,
    scale: Int,
): String =
    numberFormat(maxFractionDigits = scale)
        .apply { minimumFractionDigits = scale }
        .format(BigDecimal.valueOf(unscaled, scale))

/**
 * The formatter every number in this package is rendered through, and the one `MeasureFormats.kt` hands to
 * `MeasureFormat`.
 */
internal fun numberFormat(
    maxFractionDigits: Int,
    grouping: Boolean = false,
): NumberFormat =
    displayNumberFormat(formattingLocale()).apply {
        maximumFractionDigits = maxFractionDigits
        minimumFractionDigits = 0
        isGroupingUsed = grouping
        roundingMode = IcuBigDecimal.ROUND_HALF_UP
    }

/** [this], with a negative zero flattened to a plain one. */
internal fun Double.withoutNegativeZero(maxFractionDigits: Int): Double =
    if (this <= ZERO && roundToFractionDigits(maxFractionDigits) == ZERO) ZERO else this

/** A whole count as the user reads it, with thousands grouped: `12`, `2,140`, `2 140`. */
fun formatCount(value: Long): String = integerFormat().format(value)

/** The same, for the [Int] most counts actually are. */
fun formatCount(value: Int): String = formatCount(value.toLong())

/** One integer [NumberFormat] per locale per thread. */
private val integerFormats = ThreadLocal<MutableMap<Locale, NumberFormat>>()

private fun integerFormat(): NumberFormat {
    val locale = formattingLocale()
    return integerFormats.perThread().getOrPut(locale) {
        NumberFormat.getIntegerInstance(locale).apply { isGroupingUsed = true }
    }
}

/** One [NumberFormat] per locale per thread, configured afresh by each [numberFormat] call. */
private val displayNumberFormats = ThreadLocal<MutableMap<Locale, NumberFormat>>()

private fun displayNumberFormat(locale: Locale): NumberFormat =
    displayNumberFormats.perThread().getOrPut(locale) { NumberFormat.getInstance(locale) }

/** This thread's map, created on its first use. */
internal fun <K, V> ThreadLocal<MutableMap<K, V>>.perThread(): MutableMap<K, V> =
    get() ?: mutableMapOf<K, V>().also(::set)

/** [this] rounded to the decimals [formatNumber] would show it to. */
internal fun Double.roundToFractionDigits(fractionDigits: Int): Double =
    BigDecimal(toString()).setScale(fractionDigits, RoundingMode.HALF_UP).toDouble()

/** [text] as a number, or null when it is not one. Null means malformed and nothing else. */
internal fun parseNumber(text: String): Double? {
    val trimmed = text.trim()
    if (trimmed.isEmpty()) return null

    val parsed = trimmed.parseAsciiDecimal() ?: trimmed.parseLocalizedDecimal()

    return parsed?.takeIf { it.isFinite() }
}

/** A plain decimal, with `.`. */
private fun String.parseAsciiDecimal(): Double? {
    if (!ASCII_DECIMAL.matches(this)) return null

    val separator = indexOfFirst { it == '.' || it == ',' }
    if (separator < 0) return toDoubleOrNull()

    return if (isGroupingSeparatorAt(separator)) {
        removeRange(separator, separator + 1).toDoubleOrNull()
    } else {
        replace(',', '.').toDoubleOrNull()
    }
}

/** Whether the separator at [index] is grouping thousands. */
private fun String.isGroupingSeparatorAt(index: Int): Boolean {
    val isThousandsShaped = length - index - 1 == GROUP_SIZE
    return isThousandsShaped && this[index] == localeGroupingSeparator() && hasLeadingGroupBefore(index)
}

/**
 * Whether the digits before [index] are a group a grouped number can start with: one to three of them, and not opening
 * with a zero.
 */
private fun String.hasLeadingGroupBefore(index: Int): Boolean {
    val start = if (first() == '+' || first() == '-') 1 else 0
    return index - start in 1..GROUP_SIZE && this[start] != '0'
}

private fun localeGroupingSeparator(): Char = DecimalFormatSymbols.getInstance(formattingLocale()).groupingSeparator

/** [NumberFormat] parses leniently — it reads `12abc` as 12 and stops. */
private fun String.parseLocalizedDecimal(): Double? {
    val symbols = DecimalFormatSymbols.getInstance(formattingLocale())
    if (contains(symbols.exponentSeparator, ignoreCase = true)) return null

    val position = ParsePosition(0)
    val format = NumberFormat.getInstance(formattingLocale()).apply { isParseStrict = true }
    val parsed = format.parse(this, position)
    return parsed?.toDouble()?.takeIf { position.index == length }
}

private val ASCII_DECIMAL = Regex("""[+-]?(\d+([.,]\d*)?|[.,]\d+)""")

/** How many digits a thousands group holds, in every locale this app renders in. */
private const val GROUP_SIZE = 3

private const val ZERO = 0.0

/** The locale numbers are rendered in. */
internal fun formattingLocale(): Locale = Locale.getDefault(Locale.Category.FORMAT)
