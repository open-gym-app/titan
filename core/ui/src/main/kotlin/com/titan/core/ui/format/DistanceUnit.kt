package com.titan.core.ui.format

import android.icu.util.MeasureUnit
import com.titan.core.domain.model.CENTIMETRES_PER_KILOMETRE
import com.titan.core.domain.model.CENTIMETRES_PER_METRE
import com.titan.core.domain.model.CENTIMETRES_PER_MILE
import com.titan.core.domain.model.CENTIMETRES_PER_YARD
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.UnitSystem

/** A unit a distance can be shown in, and how many centimetres of it there are. */
enum class DistanceUnit(
    /** How many centimetres make one of this unit. */
    val centimetres: Double,

    /**
     * How many tenths of a millimetre make one of this unit — the same length as [centimetres], as an integer. The
     * tenth of a millimetre is the coarsest length every unit here is a whole number of: a yard is 9,144 of them and a
     * mile 16,093,440.
     */
    internal val decimillimetres: Long,

    /** The CLDR unit this. */
    internal val measureUnit: MeasureUnit,

    /** How many decimals a distance in this unit is shown to. */
    internal val fractionDigits: Int,

    /** How many decimals a distance typed in this unit keeps. */
    internal val entryFractionDigits: Int,
) {
    METRE(
        centimetres = CENTIMETRES_PER_METRE,
        decimillimetres = 10_000,
        measureUnit = MeasureUnit.METER,
        fractionDigits = 0,
        entryFractionDigits = 0,
    ),
    KILOMETRE(
        centimetres = CENTIMETRES_PER_KILOMETRE,
        decimillimetres = 10_000_000,
        measureUnit = MeasureUnit.KILOMETER,
        fractionDigits = 2,
        entryFractionDigits = 3,
    ),
    YARD(
        centimetres = CENTIMETRES_PER_YARD,
        decimillimetres = 9_144,
        measureUnit = MeasureUnit.YARD,
        fractionDigits = 0,
        entryFractionDigits = 0,
    ),
    MILE(
        centimetres = CENTIMETRES_PER_MILE,
        decimillimetres = 16_093_440,
        measureUnit = MeasureUnit.MILE,
        fractionDigits = 2,
        entryFractionDigits = 3,
    ),
    ;

    /** What the unit is called next to a number: `m`, `km`, `yd`, `mi` — and `jardas` or `milhas`. */
    val suffix: String get() = unitSymbol(measureUnit)
}

/** The unit [centimetres] reads best in, for a user on this system. */
fun UnitSystem.distanceUnitFor(centimetres: Long): DistanceUnit =
    when (this) {
        UnitSystem.METRIC ->
            if (centimetres.readsUnder(DistanceUnit.KILOMETRE.centimetres, DistanceUnit.METRE)) {
                DistanceUnit.METRE
            } else {
                DistanceUnit.KILOMETRE
            }

        UnitSystem.IMPERIAL ->
            if (centimetres.readsUnder(DistanceUnit.MILE.centimetres * MILE_THRESHOLD, DistanceUnit.YARD)) {
                DistanceUnit.YARD
            } else {
                DistanceUnit.MILE
            }
    }

/** Whether [this] many centimetres are still under [threshold] as [unit] would show them. */
private fun Long.readsUnder(
    threshold: Double,
    unit: DistanceUnit,
): Boolean = (this / unit.centimetres).roundToFractionDigits(unit.fractionDigits) * unit.centimetres < threshold

/** The fraction of a mile under which a distance reads better in yards. */
private const val MILE_THRESHOLD = 0.5

/** The unit every distance is typed in on this system: kilometres or miles. */
val UnitSystem.distanceEntryUnit: DistanceUnit
    get() = when (this) {
        UnitSystem.METRIC -> DistanceUnit.KILOMETRE
        UnitSystem.IMPERIAL -> DistanceUnit.MILE
    }

/**
 * The units one exercise's set fields are parsed in: the system's distance unit, and what a bare number in its time
 * field counts for the exercise's mode.
 */
data class EntryUnits(
    val distanceUnit: DistanceUnit,
    val bareClockNumber: BareClockNumber,
) {
    companion object {
        /** The units [exercise]'s fields take on [unitSystem]. A null exercise takes the fallbacks. */
        fun of(
            exercise: Exercise?,
            unitSystem: UnitSystem,
        ): EntryUnits =
            EntryUnits(
                distanceUnit = unitSystem.distanceEntryUnit,
                bareClockNumber = exercise?.type.bareClockNumber,
            )
    }
}
