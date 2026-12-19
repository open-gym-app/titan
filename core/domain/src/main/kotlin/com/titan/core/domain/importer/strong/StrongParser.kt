package com.titan.core.domain.importer.strong

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.SourceDistanceUnit
import com.titan.core.domain.importer.SourceDurationUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.LineDraft
import com.titan.core.domain.importer.csv.OnePass
import com.titan.core.domain.importer.csv.SetColumns
import com.titan.core.domain.importer.csv.SetRowReading
import com.titan.core.domain.importer.csv.UnitColumn
import com.titan.core.domain.importer.csv.WorkoutDraft
import com.titan.core.domain.importer.csv.readCsv
import com.titan.core.domain.model.SetType
import java.util.Locale

/**
 * Reads the workout history the Strong app exports: Settings › Export Strong Data on iOS, Export Data on Android. A
 * set's `Seconds` is how long it lasted.
 */
class StrongParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        readCsv(source, context) { header ->
            if (header.containsAll(SIGNATURE)) OnePass(StrongReading(header, context)) else null
        }
}

/** One pass over an export's rows, building the workouts as it goes. */
private class StrongReading(
    private val header: CsvHeader,
    private val context: ImportContext,
) : SetRowReading(SuffixedExerciseNames(STRONG_CATALOGUE_NAMES), required = "a date and an exercise") {

    private val sets = SetColumns(
        header = header,
        unitSystem = context.unitSystem,
        reps = REPS,
        weights = listOfNotNull(header.figures(WEIGHT, SourceWeightUnit::parse)),
        weightUnit = WEIGHT_UNIT,
        distances = listOfNotNull(header.figures(DISTANCE, SourceDistanceUnit::parse)),
        distanceUnit = DISTANCE_UNIT,
        duration = UnitColumn(SECONDS, SourceDurationUnit.SECOND),
        rpe = RPE,
    )
    private val durationColumn = (header.qualified(DURATION) ?: header.qualified(WORKOUT_DURATION))?.name
    private val drafts = LinkedHashMap<WorkoutKey, WorkoutDraft<ImportedExercise>>()

    override val workouts get() = drafts.values

    override fun readRow(record: List<String>) {
        val date = header[record, DATE] ?: return
        val exerciseName = header[record, EXERCISE_NAME] ?: return
        val key = WorkoutKey(header[record, WORKOUT_NUMBER], date, header[record, WORKOUT_NAME])
        val workout = drafts[key] ?: startWorkout(key) ?: return

        workout.durationSeconds = workout.durationSeconds
            ?: SourceValues.elapsedSeconds(durationColumn?.let { header[record, it] })
        if (workout.notes.isEmpty) workout.notes.add(header[record, WORKOUT_NOTES])

        val line = workout.lines.lastOrNull()?.takeIf { it.exercise.name == exerciseName }
            ?: LineDraft(exercise(exerciseName), assisted = SuffixedExerciseNames.isAssisted(exerciseName))
                .also(workout.lines::add)
        val marker = header[record, SET_ORDER]?.lowercase(Locale.ROOT)
        if (marker == REST_TIMER) {
            SourceValues.elapsedSeconds(header[record, SECONDS])?.let { restAfterLastSet(line, it) }
            return
        }
        line.notes.add(header[record, NOTES])
        if (marker != NOTE) {
            line.addSet(sets.read(record, marker?.let(SET_TYPES::get) ?: SetType.NORMAL, line.assisted))
        }
    }

    /** A new workout for [key], or null when its date does not read. */
    private fun startWorkout(key: WorkoutKey): WorkoutDraft<ImportedExercise>? {
        val startedAt = SourceValues.localTimestamp(key.date, context.zone) ?: return null
        return WorkoutDraft<ImportedExercise>(startedAt, key.name).also { drafts[key] = it }
    }

    /** A rest timer row: the rest after the set before it, if there is one to attach it to. */
    private fun restAfterLastSet(
        line: LineDraft<ImportedExercise>,
        seconds: Long,
    ) {
        if (line.sets.isNotEmpty()) line.sets[line.sets.lastIndex] = line.sets.last().copy(restAfter = seconds)
    }
}

/** The column of [name]'s figures, or the one called by its unit alone. */
private fun <U : Any> CsvHeader.figures(
    name: String,
    parse: (String) -> U?,
): UnitColumn<U>? =
    qualified(name)?.let { UnitColumn(it, parse) }
        ?: columns.firstNotNullOfOrNull { column -> parse(column)?.let { UnitColumn(column, it) } }

/** What tells one workout's rows from another's. */
private data class WorkoutKey(
    val number: String?,
    val date: String,
    val name: String?,
)

private const val DATE = "Date"
private const val WORKOUT_NUMBER = "Workout #"
private const val WORKOUT_NAME = "Workout Name"
private const val DURATION = "Duration"
private const val WORKOUT_DURATION = "Workout Duration"
private const val EXERCISE_NAME = "Exercise Name"
private const val SET_ORDER = "Set Order"
private const val WEIGHT = "Weight"
private const val WEIGHT_UNIT = "Weight Unit"
private const val REPS = "Reps"
private const val RPE = "RPE"
private const val DISTANCE = "Distance"
private const val DISTANCE_UNIT = "Distance Unit"
private const val SECONDS = "Seconds"
private const val NOTES = "Notes"
private const val WORKOUT_NOTES = "Workout Notes"

/** The columns every Strong export has had, and nothing else has all of. */
private val SIGNATURE = listOf(DATE, WORKOUT_NAME, EXERCISE_NAME, SET_ORDER)

/** `Set Order` values that are not a set, lowercased. */
private const val REST_TIMER = "rest timer"
private const val NOTE = "note"

/** `Set Order` values that mark a set's type, lowercased; a number is a working set. */
private val SET_TYPES = mapOf(
    "w" to SetType.WARMUP,
    "d" to SetType.DROP_SET,
    "f" to SetType.FAILURE,
)
