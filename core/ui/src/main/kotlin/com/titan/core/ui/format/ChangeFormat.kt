package com.titan.core.ui.format

import android.icu.text.NumberFormat
import kotlin.math.absoluteValue

/** A signed ratio as an unsigned percentage: `0.184` becomes `18%`. */
fun formatPercentChange(ratio: Double): String =
    NumberFormat.getPercentInstance(formattingLocale())
        .apply { maximumFractionDigits = 0 }
        .format(ratio.absoluteValue)

/**
 * A decimal without its sign: `3.2` stays `3.2`, and `-0.42` becomes `0.4`.
 *
 * @param maxFractionDigits how precise to be.
 */
fun formatMagnitude(
    value: Double,
    maxFractionDigits: Int,
): String = formatNumber(value = value.absoluteValue, maxFractionDigits = maxFractionDigits)
