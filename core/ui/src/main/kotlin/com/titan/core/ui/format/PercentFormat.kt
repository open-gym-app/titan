package com.titan.core.ui.format

import android.icu.text.DecimalFormatSymbols
import android.icu.text.NumberFormat
import kotlin.math.roundToInt
import android.icu.math.BigDecimal as IcuBigDecimal

/** The percent symbol this locale writes, for a label that shows it without a number in front of it. */
val percentSuffix: String get() = DecimalFormatSymbols.getInstance(formattingLocale()).percent.toString()

/** How many decimals a percentage is shown to: one. */
private const val PERCENT_FRACTION_DIGITS = 1

/** 100%, in the tenths of a percent every figure here is expressed in. */
private const val TENTHS_PER_WHOLE = 1_000.0

/** One percent, in tenths. */
private const val TENTHS_PER_PERCENT = 10.0

/** [tenths] of a percent as the user reads it, symbol included: `155` becomes `15.5%`. */
fun formatPercentTenths(tenths: Int): String =
    NumberFormat.getPercentInstance(formattingLocale())
        .apply {
            maximumFractionDigits = PERCENT_FRACTION_DIGITS
            minimumFractionDigits = 0
            roundingMode = IcuBigDecimal.ROUND_HALF_UP
        }
        .format(tenths / TENTHS_PER_WHOLE)

/** The same figure with no symbol: `155` becomes `15.5`. */
fun formatPercentTenthsValue(tenths: Int): String = formatNumber(tenths / TENTHS_PER_PERCENT, PERCENT_FRACTION_DIGITS)

/** A user's typed percentage back into storage, in tenths: `15.5` becomes `155`. */
fun parsePercentTenths(text: String): Int? = parseNumber(text)?.let { (it * TENTHS_PER_PERCENT).roundToInt() }
