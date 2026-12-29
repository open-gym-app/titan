package com.titan.core.domain.importer.fitbod

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.SourceDistanceUnit
import com.titan.core.domain.importer.SourceDurationUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.CsvLayout
import com.titan.core.domain.importer.csv.LineDraft
import com.titan.core.domain.importer.csv.OnePass
import com.titan.core.domain.importer.csv.SetColumns
import com.titan.core.domain.importer.csv.SetRowReading
import com.titan.core.domain.importer.csv.UnitColumn
import com.titan.core.domain.importer.csv.WorkoutDraft
import com.titan.core.domain.importer.csv.figure
import com.titan.core.domain.importer.csv.readCsv
import com.titan.core.domain.model.SetType
import kotlin.math.abs
import kotlin.math.roundToLong

/**
 * Reads the workout history Fitbod exports, `WorkoutExport.csv`, and the extract Fitbod's support sends to users of the
 * Android app.
 */
class FitbodParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult = readCsv(source, context) { header -> FitbodReading.layout(header, context) }

    internal companion object {

        /** Fitbod's own pounds to the kilogram, the factor its export converts with. */
        const val POUNDS_PER_KILOGRAM = 2.20462

        /**
         * [kilograms], as a Fitbod export writes a weight, in milligrams: the pound figure the user typed when the
         * kilograms are Fitbod's conversion of one, and the kilograms as written otherwise.
         */
        fun milligrams(kilograms: Double): Long {
            if (wholeHundredths(kilograms * HUNDREDTHS, KILOGRAM_TOLERANCE)) {
                return SourceWeightUnit.KILOGRAM.toMilligrams(kilograms)
            }
            val hundredthsOfPound = kilograms * POUNDS_PER_KILOGRAM * HUNDREDTHS
            return if (wholeHundredths(hundredthsOfPound, POUND_TOLERANCE)) {
                SourceWeightUnit.POUND.toMilligrams(hundredthsOfPound.roundToLong() / HUNDREDTHS)
            } else {
                SourceWeightUnit.KILOGRAM.toMilligrams(kilograms)
            }
        }

        private fun wholeHundredths(
            hundredths: Double,
            tolerance: Double,
        ): Boolean = abs(hundredths - Math.rint(hundredths)) < tolerance

        private const val HUNDREDTHS = 100.0

        /** In hundredths of a kilogram: floating-point noise on a figure like `1.1`, no more. */
        private const val KILOGRAM_TOLERANCE = 1e-6

        /** In hundredths of a pound: a hundred-thousandth of a pound. */
        private const val POUND_TOLERANCE = 1e-3
    }
}

/** One pass over an export's rows, building the workouts as it goes. */
private class FitbodReading(
    private val header: CsvHeader,
    private val context: ImportContext,
    private val exerciseColumn: String,
    private val sets: SetColumns,
) : SetRowReading(
    SuffixedExerciseNames(FITBOD_CATALOGUE_NAMES, leadingEquipment = true),
    required = "a date and an exercise",
) {
    private val drafts = LinkedHashMap<Long, WorkoutDraft<ImportedExercise>>()

    override val workouts get() = drafts.values

    override fun readRow(record: List<String>) {
        val date = header[record, DATE]
        val startedAt = SourceValues.localTimestamp(date, context.zone)
            ?: SourceValues.localDateAtNoon(date, context.zone)
            ?: return
        val exerciseName = header[record, exerciseColumn] ?: return

        val workout = drafts.getOrPut(startedAt) { WorkoutDraft(startedAt) }
        val line = workout.lines.lastOrNull()?.takeIf { it.exercise.name == exerciseName }
            ?: LineDraft(exercise(exerciseName), assisted = SuffixedExerciseNames.namesAssistance(exerciseName))
                .also(workout.lines::add)
        line.notes.add(header[record, NOTE])
        val type = if (header[record, IS_WARMUP].equals(TRUE, ignoreCase = true)) SetType.WARMUP else SetType.NORMAL
        val set = sets.read(record, type, line.assisted)
        line.addSet(
            if (!line.assisted && isHoldInReps(set, header[record, MULTIPLIER])) {
                set.copy(reps = null, duration = set.reps?.toLong())
            } else {
                set
            },
        )
    }

    /**
     * Whether [set] is a hold an older Fitbod wrote in reps: counted, with no time or distance, under a [multiplier] of
     * `0`, which Fitbod gives only to exercises it does not count by weight.
     */
    private fun isHoldInReps(
        set: ImportedSet,
        multiplier: String?,
    ): Boolean =
        SourceValues.decimal(multiplier) == 0.0 && (set.reps ?: 0) > 0 && (set.duration ?: 0L) == 0L &&
            (set.distance ?: 0L) == 0L

    companion object {

        /** [header]'s layout, or null when it is not a Fitbod export's. */
        fun layout(
            header: CsvHeader,
            context: ImportContext,
        ): CsvLayout? {
            val exercise = listOf(EXERCISE, EXERCISE_NAME).firstOrNull(header::contains)
            val weight = header.figures(WEIGHT, SourceWeightUnit::parse)
            if (exercise == null || weight == null || !header.containsAll(listOf(DATE, REPS, IS_WARMUP))) return null
            val distance = header.figures(DISTANCE, SourceDistanceUnit::parse)
            val duration = header.figures(DURATION, SourceDurationUnit::parse)
            val sets = SetColumns(
                header = header,
                unitSystem = context.unitSystem,
                reps = REPS,
                weights = listOf(weight),
                distances = listOfNotNull(distance),
                duration = duration,
                milligrams = { unit, figure ->
                    if (unit == SourceWeightUnit.POUND) unit.toMilligrams(figure) else FitbodParser.milligrams(figure)
                },
            )
            return OnePass(
                reading = FitbodReading(header, context, exercise, sets),
                problem = listOfNotNull(weight, distance, duration).firstNotNullOfOrNull(UnitColumn<*>::problem),
            )
        }

        /**
         * The column for [name]'s figures, as the app's export writes it (`Weight(kg)`) or as the support extract does
         * (`weight_kg`), or null when the header has neither.
         */
        private fun <U : Any> CsvHeader.figures(
            name: String,
            parse: (String) -> U?,
        ): UnitColumn<U>? = (qualified(name) ?: suffixed(name).firstOrNull())?.let { UnitColumn(it, parse) }
    }
}

private const val DATE = "Date"
private const val EXERCISE = "Exercise"
private const val EXERCISE_NAME = "exercise_name"
private const val REPS = "Reps"
private const val WEIGHT = "Weight"
private const val DURATION = "Duration"
private const val DISTANCE = "Distance"
private const val IS_WARMUP = "isWarmup"
private const val NOTE = "Note"
private const val MULTIPLIER = "multiplier"

/** What `isWarmup` says for a warm-up, in any case. */
private const val TRUE = "true"
