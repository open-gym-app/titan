package com.titan.core.domain.importer.csv

import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.SourceDistanceUnit
import com.titan.core.domain.importer.SourceDurationUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.UnitSystem
import kotlin.math.roundToInt

/**
 * The columns an export writes a set in, one set a row. A weight or a distance is in the unit its header names, else
 * the one its row names, else the user's.
 *
 * @param weights the weight columns; a row's weight is the first that has a figure.
 * @param weightUnit the column naming a row's weight unit, if the export has one.
 * @param distances the distance columns, read like [weights].
 * @param distanceUnit the column naming a row's distance unit, if the export has one.
 * @param duration how long the set lasted, in seconds when the header names no unit.
 * @param milligrams what a weight figure in a unit is in milligrams.
 */
internal class SetColumns(
    private val header: CsvHeader,
    private val unitSystem: UnitSystem,
    private val reps: String,
    private val weights: List<UnitColumn<SourceWeightUnit>>,
    private val weightUnit: String? = null,
    private val distances: List<UnitColumn<SourceDistanceUnit>>,
    private val distanceUnit: String? = null,
    private val duration: UnitColumn<SourceDurationUnit>?,
    private val rpe: String? = null,
    private val milligrams: (SourceWeightUnit, Double) -> Long = SourceWeightUnit::toMilligrams,
) {
    /**
     * The set [record] describes, or one with nothing recorded when a figure in it does not read. The weight of an
     * [assisted] one is left out: it is a counterweight.
     */
    fun read(
        record: List<String>,
        type: SetType,
        assisted: Boolean,
    ): ImportedSet {
        val reps = Figure.of(header[record, reps]) { SourceValues.decimal(it)?.roundToInt() }
        val weight = header.figure(record, weights.takeUnless { assisted }.orEmpty()) { figure, unit ->
            val known = unit ?: rowUnit(record, weightUnit, SourceWeightUnit::parse) ?: SourceWeightUnit.of(unitSystem)
            milligrams(known, figure)
        }
        val distance = header.figure(record, distances) { figure, unit ->
            (unit ?: rowUnit(record, distanceUnit, SourceDistanceUnit::parse) ?: SourceDistanceUnit.of(unitSystem))
                .toCentimetres(figure)
        }
        val duration = Figure.of(duration?.let { header[record, it.name] }) {
            (duration?.unit ?: SourceDurationUnit.SECOND).seconds(it)
        }
        if (listOf(reps, weight, distance, duration).any(Figure<*>::isUnreadable)) return ImportedSet(setType = type)
        return ImportedSet(
            setType = type,
            reps = reps.value,
            weight = weight.value,
            duration = duration.value,
            distance = distance.value,
            rpe = rpe?.let { rpeTenths(header[record, it]) },
        )
    }

    private fun <U : Any> rowUnit(
        record: List<String>,
        column: String?,
        parse: (String) -> U?,
    ): U? = column?.let { header[record, it] }?.let(parse)
}

/** [text], an RPE as it is said (`8.5`), times ten as Titan stores it. */
internal fun rpeTenths(text: String?): Int? = SourceValues.decimal(text)?.let { (it * RPE_SCALE).roundToInt() }

private const val RPE_SCALE = 10
