package com.titan.core.domain.importer.fitbod

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.ImportedWorkout
import com.titan.core.domain.importer.ImportedWorkoutExercise
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.RecordReading
import com.titan.core.domain.importer.SourceDistanceUnit
import com.titan.core.domain.importer.SourceDurationUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.csv.QualifiedColumn
import com.titan.core.domain.importer.readAll
import com.titan.core.domain.model.SetType
import java.time.ZoneId
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Reads the workout history Fitbod exports, `WorkoutExport.csv`, and the extract Fitbod's support sends to users of the
 * Android app.
 */
class FitbodParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        source.open().use { stream ->
            val reader = CsvReader.open(stream)
            val layout = reader.readHeader()?.let { FitbodLayout.of(it, context) }
            val problem = layout?.problem
            when {
                layout == null -> ParseResult.NotRecognised
                problem != null -> ParseResult.Malformed(problem)
                else -> FitbodReading(layout).readAll(reader, context)
            }
        }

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

/** The columns one Fitbod export has, and the units its figures are in. */
private class FitbodLayout(
    private val header: CsvHeader,
    val zone: ZoneId,
    val exerciseColumn: String,
    val weightColumn: String,
    val durationColumn: String?,
    val distanceColumn: String?,
    private val weightUnit: SourceWeightUnit?,
    val distanceUnit: SourceDistanceUnit?,
    val durationUnit: SourceDurationUnit,
    /** Why no figure in one of the columns can be read, its header naming no unit Titan knows; null when none. */
    val problem: String?,
) {
    operator fun get(
        record: List<String>,
        column: String?,
    ): String? = column?.let { header[record, it] }

    /** [kilogramsOrPounds], read in this export's weight unit, in milligrams. */
    fun milligrams(kilogramsOrPounds: Double): Long =
        when (weightUnit) {
            SourceWeightUnit.POUND -> SourceWeightUnit.POUND.toMilligrams(kilogramsOrPounds)
            else -> FitbodParser.milligrams(kilogramsOrPounds)
        }

    companion object {

        /** [header]'s layout, or null when it is not a Fitbod export's. */
        fun of(
            header: CsvHeader,
            context: ImportContext,
        ): FitbodLayout? {
            val exercise = listOf(EXERCISE, EXERCISE_NAME).firstOrNull(header::contains)
            val weight = column(header, WEIGHT)
            if (exercise == null || weight == null || !header.containsAll(listOf(DATE, REPS, IS_WARMUP))) return null
            val duration = column(header, DURATION)
            val distance = column(header, DISTANCE)

            val weightUnit = weight.qualifier
                ?.let(SourceWeightUnit::parse)
                ?: SourceWeightUnit.of(context.unitSystem).takeIf { weight.qualifier == null }
            val distanceUnit = distance?.qualifier
                ?.let(SourceDistanceUnit::parse)
                ?: SourceDistanceUnit.of(context.unitSystem).takeIf { distance?.qualifier == null }
            val durationUnit = duration?.qualifier
                ?.let(SourceDurationUnit::parse)
                ?: SourceDurationUnit.SECOND.takeIf { duration?.qualifier == null }
            val problem = listOfNotNull(
                weight.takeIf { weightUnit == null },
                distance.takeIf { distanceUnit == null },
                duration.takeIf { durationUnit == null },
            ).firstOrNull()?.let { "the column \"${it.name}\" is not in a unit Titan reads" }

            return FitbodLayout(
                header = header,
                zone = context.zone,
                exerciseColumn = exercise,
                weightColumn = weight.name,
                durationColumn = duration?.name,
                distanceColumn = distance?.name,
                weightUnit = weightUnit,
                distanceUnit = distanceUnit,
                durationUnit = durationUnit ?: SourceDurationUnit.SECOND,
                problem = problem,
            )
        }

        /**
         * The column for [name], as the app's export writes it (`Weight(kg)`) or as the support extract does
         * (`weight_kg`), or null when the header has neither.
         */
        private fun column(
            header: CsvHeader,
            name: String,
        ): QualifiedColumn? = header.qualified(name) ?: header.suffixed(name).firstOrNull()
    }
}

/** One pass over an export's rows, building the workouts as it goes. */
private class FitbodReading(private val layout: FitbodLayout) : RecordReading {

    private val names = SuffixedExerciseNames(FITBOD_CATALOGUE_NAMES, leadingEquipment = true)
    private val exercises = HashMap<String, ImportedExercise>()
    private val workouts = LinkedHashMap<Long, WorkoutDraft>()
    private var rows = 0

    override var setCount = 0
        private set

    override fun read(record: List<String>) {
        rows++
        val date = layout[record, DATE]
        val startedAt = SourceValues.localTimestamp(date, layout.zone)
            ?: SourceValues.localDateAtNoon(date, layout.zone)
            ?: return
        val exerciseName = layout[record, layout.exerciseColumn] ?: return

        val workout = workouts.getOrPut(startedAt) { WorkoutDraft(startedAt) }
        val block = workout.blocks.lastOrNull()?.takeIf { it.exercise.name == exerciseName }
            ?: ExerciseDraft(exercises.getOrPut(exerciseName) { names.exercise(exerciseName) })
                .also(workout.blocks::add)
        block.note(layout[record, NOTE])
        block.sets += set(record, block.isAssisted)
        setCount++
    }

    override fun result(): ParseResult =
        if (workouts.isEmpty() && rows > 0) {
            ParseResult.Malformed("none of the export's $rows rows has a date and an exercise that can be read")
        } else {
            ParseResult.Parsed(ImportedHistory(workouts = workouts.values.map(WorkoutDraft::toWorkout)))
        }

    /** The set [record] describes, or one with nothing recorded when a figure in it is not a number. */
    private fun set(
        record: List<String>,
        assisted: Boolean,
    ): ImportedSet {
        val type = if (layout[record, IS_WARMUP].equals(TRUE, ignoreCase = true)) SetType.WARMUP else SetType.NORMAL
        val weightText = layout[record, layout.weightColumn].takeUnless { assisted }
        val repsText = layout[record, REPS]
        val durationText = layout[record, layout.durationColumn]
        val distanceText = layout[record, layout.distanceColumn]
        val weight = SourceValues.decimal(weightText)
        val reps = SourceValues.decimal(repsText)
        val duration = layout.durationUnit.seconds(durationText)
        val distance = SourceValues.decimal(distanceText)
        val unreadable = SourceValues.isUnread(weightText, weight) || SourceValues.isUnread(repsText, reps) ||
            SourceValues.isUnread(durationText, duration) || SourceValues.isUnread(distanceText, distance)
        if (unreadable) return ImportedSet(setType = type)

        val performed = ImportedSet(
            setType = type,
            reps = reps?.roundToInt(),
            weight = weight?.let(layout::milligrams),
            duration = duration,
            distance = distance?.let { layout.distanceUnit?.toCentimetres(it) },
        )
        return if (!assisted && isHoldInReps(performed, layout[record, MULTIPLIER])) {
            performed.copy(reps = null, duration = performed.reps?.toLong())
        } else {
            performed
        }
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
}

private class WorkoutDraft(val startedAt: Long) {

    val blocks = mutableListOf<ExerciseDraft>()

    fun toWorkout() = ImportedWorkout(startedAt = startedAt, exercises = blocks.map(ExerciseDraft::toLine))
}

private class ExerciseDraft(val exercise: ImportedExercise) {
    val sets = mutableListOf<ImportedSet>()

    /** Whether the exercise names assistance, whose weight is a counterweight. */
    val isAssisted: Boolean = SuffixedExerciseNames.namesAssistance(exercise.name)
    private val notes = LinkedHashSet<String>()

    fun note(text: String?) {
        SourceValues.note(text)?.let(notes::add)
    }

    fun toLine() =
        ImportedWorkoutExercise(
            exercise = exercise,
            sets = sets.toList(),
            notes = notes.joinToString("\n").ifEmpty { null },
        )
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
