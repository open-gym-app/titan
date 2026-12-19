package com.titan.core.domain.importer

import com.titan.core.domain.model.CENTIMETRES_PER_FOOT
import com.titan.core.domain.model.CENTIMETRES_PER_KILOMETRE
import com.titan.core.domain.model.CENTIMETRES_PER_METRE
import com.titan.core.domain.model.CENTIMETRES_PER_MILE
import com.titan.core.domain.model.CENTIMETRES_PER_YARD
import com.titan.core.domain.model.MILLIGRAMS_PER_KILOGRAM
import com.titan.core.domain.model.MILLIGRAMS_PER_POUND
import com.titan.core.domain.model.MILLIMETRES_PER_CENTIMETRE
import com.titan.core.domain.model.MILLIMETRES_PER_INCH
import com.titan.core.domain.model.UnitSystem
import java.util.Locale
import kotlin.math.roundToLong

/** The unit a source wrote a weight in, and the one conversion from it to Titan's milligrams. */
enum class SourceWeightUnit(private val milligrams: Double) {
    KILOGRAM(MILLIGRAMS_PER_KILOGRAM),
    POUND(MILLIGRAMS_PER_POUND),
    ;

    /** [value] in milligrams, rounded to the nearest one. */
    fun toMilligrams(value: Double): Long = (value * milligrams).roundToLong()

    companion object {

        private val LABELS = mapOf(
            "kg" to KILOGRAM,
            "kgs" to KILOGRAM,
            "kilogram" to KILOGRAM,
            "kilograms" to KILOGRAM,
            "lb" to POUND,
            "lbs" to POUND,
            "pound" to POUND,
            "pounds" to POUND,
        )

        /** The unit a figure with no unit beside it is read in: the one [unitSystem] displays. */
        fun of(unitSystem: UnitSystem): SourceWeightUnit =
            when (unitSystem) {
                UnitSystem.METRIC -> KILOGRAM
                UnitSystem.IMPERIAL -> POUND
            }

        /** The unit [label] names — `kg`, `lbs`, `Pounds` — or null when it names none. */
        fun parse(label: String): SourceWeightUnit? = LABELS[unitKey(label)]
    }
}

/**
 * A weight as a cell writes it, the unit after the number — `64.5kg`, `142 lbs`, `95.5KG` — or with no unit at all,
 * `80`.
 *
 * @property value the number, as written.
 * @property unit the unit written after it, or null when there was none.
 */
data class WeightFigure(
    val value: Double,
    val unit: SourceWeightUnit?,
) {
    /** [value] in milligrams: in [unit], or in [fallback] when the cell named none. */
    fun milligrams(fallback: SourceWeightUnit): Long = (unit ?: fallback).toMilligrams(value)

    companion object {

        /** Everything up to the first letter, and the word that starts there. */
        private val FIGURE = Regex("([^\\p{L}]*)(\\p{L}[\\p{L}.]*)?")

        /**
         * [text] as a figure and its unit, or null when it is blank, its number does not read as [SourceValues.decimal]
         * reads one, or what follows the number is not a weight unit.
         */
        fun parse(text: String?): WeightFigure? {
            val match = FIGURE.matchEntire(text?.trim().orEmpty()) ?: return null
            val value = SourceValues.decimal(match.groupValues[1]) ?: return null
            val label = match.groupValues[2]
            if (label.isEmpty()) return WeightFigure(value, unit = null)
            return SourceWeightUnit.parse(label)?.let { WeightFigure(value, it) }
        }
    }
}

/** The unit a source wrote a distance in, and the one conversion from it to Titan's centimetres. */
enum class SourceDistanceUnit(private val centimetres: Double) {
    METRE(CENTIMETRES_PER_METRE),
    KILOMETRE(CENTIMETRES_PER_KILOMETRE),

    /** The international foot, 0.3048 m. */
    FOOT(CENTIMETRES_PER_FOOT),
    YARD(CENTIMETRES_PER_YARD),

    /** The international mile, 1,609.344 m. */
    MILE(CENTIMETRES_PER_MILE),
    ;

    /** [value] in centimetres, rounded to the nearest one. */
    fun toCentimetres(value: Double): Long = (value * centimetres).roundToLong()

    companion object {

        private val LABELS = mapOf(
            "m" to METRE,
            "meter" to METRE,
            "meters" to METRE,
            "metre" to METRE,
            "metres" to METRE,
            "km" to KILOMETRE,
            "kms" to KILOMETRE,
            "kilometer" to KILOMETRE,
            "kilometers" to KILOMETRE,
            "kilometre" to KILOMETRE,
            "kilometres" to KILOMETRE,
            "ft" to FOOT,
            "foot" to FOOT,
            "feet" to FOOT,
            "yd" to YARD,
            "yds" to YARD,
            "yard" to YARD,
            "yards" to YARD,
            "mi" to MILE,
            "mile" to MILE,
            "miles" to MILE,
        )

        /**
         * The unit a distance with no unit beside it is read in: the long distance [unitSystem] displays, kilometres or
         * miles.
         */
        fun of(unitSystem: UnitSystem): SourceDistanceUnit =
            when (unitSystem) {
                UnitSystem.METRIC -> KILOMETRE
                UnitSystem.IMPERIAL -> MILE
            }

        /** The unit [label] names — `m`, `km`, `ft`, `yd`, `Miles`, `mi.`. — or null when it names none. */
        fun parse(label: String): SourceDistanceUnit? = LABELS[unitKey(label)]
    }
}

/** The unit a source wrote a body circumference in, and the one conversion from it to Titan's millimetres. */
enum class SourceLengthUnit(private val millimetres: Double) {
    MILLIMETRE(1.0),
    CENTIMETRE(MILLIMETRES_PER_CENTIMETRE),

    /** The international inch, 25.4 mm. */
    INCH(MILLIMETRES_PER_INCH),
    ;

    /** [value] in millimetres, rounded to the nearest one. */
    fun toMillimetres(value: Double): Long = (value * millimetres).roundToLong()

    companion object {

        private val LABELS = mapOf(
            "mm" to MILLIMETRE,
            "millimeter" to MILLIMETRE,
            "millimeters" to MILLIMETRE,
            "millimetre" to MILLIMETRE,
            "millimetres" to MILLIMETRE,
            "cm" to CENTIMETRE,
            "centimeter" to CENTIMETRE,
            "centimeters" to CENTIMETRE,
            "centimetre" to CENTIMETRE,
            "centimetres" to CENTIMETRE,
            "in" to INCH,
            "inch" to INCH,
            "inches" to INCH,
        )

        /**
         * The unit a circumference with no unit beside it is read in: the one [unitSystem] measures a body in,
         * centimetres or inches.
         */
        fun of(unitSystem: UnitSystem): SourceLengthUnit =
            when (unitSystem) {
                UnitSystem.METRIC -> CENTIMETRE
                UnitSystem.IMPERIAL -> INCH
            }

        /** The unit [label] names — `cm`, `in`, `Inches` — or null when it names none. */
        fun parse(label: String): SourceLengthUnit? = LABELS[unitKey(label)]
    }
}

/** The unit a source wrote a length of time in, and the one conversion from it to Titan's seconds. */
enum class SourceDurationUnit(private val seconds: Double) {
    SECOND(1.0),
    MINUTE(SECONDS_PER_MINUTE),
    HOUR(SECONDS_PER_HOUR),
    ;

    /** [value] in seconds, rounded to the nearest one. */
    fun toSeconds(value: Double): Long = (value * seconds).roundToLong()

    /**
     * [text] as a length of time in whole seconds: a bare number in this unit, or a clock or units spelt out
     * (`1:05:00`, `1h 5m`), which say their own and are read as [SourceValues.elapsedSeconds] reads them. Null when it
     * is blank or none of those.
     */
    fun seconds(text: String?): Long? =
        SourceValues.decimal(text)?.let(::toSeconds) ?: SourceValues.elapsedSeconds(text)

    companion object {

        private val LABELS = mapOf(
            "s" to SECOND,
            "sec" to SECOND,
            "secs" to SECOND,
            "second" to SECOND,
            "seconds" to SECOND,
            "m" to MINUTE,
            "min" to MINUTE,
            "mins" to MINUTE,
            "minute" to MINUTE,
            "minutes" to MINUTE,
            "h" to HOUR,
            "hr" to HOUR,
            "hrs" to HOUR,
            "hour" to HOUR,
            "hours" to HOUR,
        )

        /** The unit [label] names — `s`, `min`, `Hours` — or null when it names none. */
        fun parse(label: String): SourceDurationUnit? = LABELS[unitKey(label)]
    }
}

private const val SECONDS_PER_MINUTE = 60.0
private const val SECONDS_PER_HOUR = 3_600.0

private fun unitKey(label: String): String = label.trim().removeSuffix(".").trim().lowercase(Locale.ROOT)
