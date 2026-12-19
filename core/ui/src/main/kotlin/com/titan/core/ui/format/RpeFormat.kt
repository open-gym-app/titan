package com.titan.core.ui.format

/** How many decimals an RPE shows. */
private const val RPE_FRACTION_DIGITS = 1

private const val RPE_SCALE = 10.0

/** [tenths] as the number a lifter reads: `6`, `7.5`, `10`. */
fun formatRpe(tenths: Int): String = formatNumber(tenths / RPE_SCALE, RPE_FRACTION_DIGITS)
