package com.titan.core.ui.format

import android.icu.util.MeasureUnit
import com.titan.core.domain.model.NANOS_PER_SECOND
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.UnitSystem
import kotlin.math.abs

/** A speed is shown in tenths: one decimal, always. */
private const val SPEED_SCALE = 1
private const val TENTHS_PER_UNIT = 10L

private const val SECONDS_PER_HOUR = 3_600L

/** Tenths of a millimetre in a centimetre: what turns a pace per centimetre into one per unit. */
private const val DECIMILLIMETRES_PER_CENTIMETRE = 100L

/** A swim's pace is read per this many of the system's short unit: 100 m, or 100 yd. */
private const val SWIM_STRETCH = 100L

/** What a pace is read per: the `/` of `/km`. */
private const val PER = "/"

/** [nanosPerCentimetre] as [style] reads it on [unitSystem], with no unit: `5:27`, `1:45`, or `30.0` for a speed. */
fun formatPaceFigure(
    nanosPerCentimetre: Long,
    style: PaceStyle,
    unitSystem: UnitSystem,
): String =
    when (style) {
        PaceStyle.SPEED -> formatDecimal(speedTenths(nanosPerCentimetre, unitSystem), SPEED_SCALE)
        PaceStyle.PACE, PaceStyle.SWIM_PACE -> formatClockValue(secondsPer(nanosPerCentimetre, style, unitSystem))
    }

/** What [formatPaceFigure] is measured in: `/km`, `/mi`, `/100 m`, `/100 yd`, `km/h` or `mph`. */
fun paceUnit(
    style: PaceStyle,
    unitSystem: UnitSystem,
): String =
    when (style) {
        PaceStyle.SPEED -> unitSymbol(unitSystem.speedUnit)
        PaceStyle.PACE -> PER + unitSystem.paceStretch.suffix
        PaceStyle.SWIM_PACE -> PER + formatWholeMeasure(SWIM_STRETCH, unitSystem.swimStretch.measureUnit)
    }

/**
 * How much faster [current] is than [previous], both in nanoseconds per centimetre, as [style] reads it and without a
 * sign: `0:17` for a pace, `1.5` for a speed — or null when the two read the same.
 */
fun formatPaceChange(
    previous: Long,
    current: Long,
    style: PaceStyle,
    unitSystem: UnitSystem,
): String? =
    when (style) {
        PaceStyle.SPEED -> {
            val change = abs(speedTenths(current, unitSystem) - speedTenths(previous, unitSystem))
            formatDecimal(change, SPEED_SCALE).takeIf { change != 0L }
        }

        PaceStyle.PACE, PaceStyle.SWIM_PACE -> {
            val change = abs(secondsPer(previous, style, unitSystem) - secondsPer(current, style, unitSystem))
            formatClockValue(change).takeIf { change != 0L }
        }
    }

/**
 * Whole seconds per the stretch [style] reads a pace over — a kilometre or mile, or 100 m or 100 yd — rounded half up.
 */
private fun secondsPer(
    nanosPerCentimetre: Long,
    style: PaceStyle,
    unitSystem: UnitSystem,
): Long {
    val stretch = when (style) {
        PaceStyle.SWIM_PACE -> unitSystem.swimStretch.decimillimetres * SWIM_STRETCH
        PaceStyle.PACE, PaceStyle.SPEED -> unitSystem.paceStretch.decimillimetres
    }
    return multiplyDivideRounded(nanosPerCentimetre, stretch, NANOS_PER_SECOND * DECIMILLIMETRES_PER_CENTIMETRE)
}

/**
 * Whole tenths of a kilometre or mile an hour, rounded half up. The hour in tenths of a nanosecond-centimetre, over the
 * pace times the unit's length.
 */
private fun speedTenths(
    nanosPerCentimetre: Long,
    unitSystem: UnitSystem,
): Long {
    val unit = unitSystem.paceStretch.decimillimetres
    if (nanosPerCentimetre <= 0L || nanosPerCentimetre > Long.MAX_VALUE / unit) return 0L
    val hour = SECONDS_PER_HOUR * TENTHS_PER_UNIT * NANOS_PER_SECOND * DECIMILLIMETRES_PER_CENTIMETRE
    val divisor = nanosPerCentimetre * unit
    return (hour + divisor / 2) / divisor
}

/**
 * [value] × [multiplier] / [divisor], rounded half up, for non-negative operands — without the product overflowing for
 * any [value] a `Long` can hold, as long as [multiplier] is at most [divisor] and [divisor] × ([multiplier] + 1) fits.
 *
 * Proof: `figures/scaling-does-not-overflow`.
 */
private fun multiplyDivideRounded(
    value: Long,
    multiplier: Long,
    divisor: Long,
): Long {
    val whole = value / divisor
    val remainder = value % divisor
    return whole * multiplier + (remainder * multiplier + divisor / 2) / divisor
}

/** The long unit a run is paced over and a ride is clocked in: the one every distance is typed in. */
private val UnitSystem.paceStretch: DistanceUnit
    get() = distanceEntryUnit

/** The short unit a swim's hundred is counted in. */
private val UnitSystem.swimStretch: DistanceUnit
    get() = when (this) {
        UnitSystem.METRIC -> DistanceUnit.METRE
        UnitSystem.IMPERIAL -> DistanceUnit.YARD
    }

private val UnitSystem.speedUnit: MeasureUnit
    get() = when (this) {
        UnitSystem.METRIC -> MeasureUnit.KILOMETER_PER_HOUR
        UnitSystem.IMPERIAL -> MeasureUnit.MILE_PER_HOUR
    }
