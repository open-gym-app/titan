package com.titan.core.ui.format

import com.titan.core.domain.model.WorkoutSet

/** How many decimals an RPE shows. */
private const val RPE_FRACTION_DIGITS = 1

private const val RPE_SCALE = 10.0

/** [tenths] as the number a lifter reads: `6`, `7.5`, `10`. */
fun formatRpe(tenths: Int): String = formatNumber(tenths / RPE_SCALE, RPE_FRACTION_DIGITS)

/** The stored value for an RPE the user picked, or null if it is off the scale. */
fun rpeTenths(rpe: Double): Int? {
    val tenths = Math.round(rpe * RPE_SCALE).toInt()
    return tenths.takeIf { it in WorkoutSet.RPE_MIN..WorkoutSet.RPE_MAX }
}
