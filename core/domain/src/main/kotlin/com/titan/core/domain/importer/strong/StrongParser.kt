package com.titan.core.domain.importer.strong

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
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.csv.QualifiedColumn
import com.titan.core.domain.importer.readAll
import com.titan.core.domain.model.SetType
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Reads the workout history the Strong app exports: Settings › Export Strong Data on iOS, Export Data on Android. A
 * set's `Seconds` is how long it lasted.
 */
class StrongParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        source.open().use { stream ->
            val reader = CsvReader.open(stream)
            val layout = reader.readHeader()?.let { StrongLayout.of(it, context) }
            layout?.let(::StrongReading)?.readAll(reader, context) ?: ParseResult.NotRecognised
        }
}

/** The columns one Strong export has, and how its figures' units are known. */
private class StrongLayout(
    private val header: CsvHeader,
    private val context: ImportContext,
    val weightColumn: String?,
    private val weightUnit: SourceWeightUnit?,
    val distanceColumn: String?,
    private val distanceUnit: SourceDistanceUnit?,
    val durationColumn: String?,
) {
    operator fun get(
        record: List<String>,
        column: String?,
    ): String? = column?.let { header[record, it] }

    /** The unit [record]'s weight is in: the header's, else the row's own, else the user's. */
    fun weightUnitOf(record: List<String>): SourceWeightUnit =
        weightUnit
            ?: header[record, WEIGHT_UNIT]?.let(SourceWeightUnit::parse)
            ?: SourceWeightUnit.of(context.unitSystem)

    /** The unit [record]'s distance is in: the header's, else the row's own, else the user's. */
    fun distanceUnitOf(record: List<String>): SourceDistanceUnit =
        distanceUnit
            ?: header[record, DISTANCE_UNIT]?.let(SourceDistanceUnit::parse)
            ?: SourceDistanceUnit.of(context.unitSystem)

    val zone get() = context.zone

    companion object {

        /** The columns every Strong export has had, and nothing else has all of. */
        private val SIGNATURE = listOf(DATE, WORKOUT_NAME, EXERCISE_NAME, SET_ORDER)

        /** [header]'s layout, or null when it is not a Strong export's. */
        fun of(
            header: CsvHeader,
            context: ImportContext,
        ): StrongLayout? {
            if (!header.containsAll(SIGNATURE)) return null
            val weight = header.qualified(WEIGHT)
                ?: header.columns.firstOrNull { SourceWeightUnit.parse(it) != null }?.let { QualifiedColumn(it, it) }
            val distance = header.qualified(DISTANCE)
                ?: header.columns.firstOrNull { SourceDistanceUnit.parse(it) != null }?.let { QualifiedColumn(it, it) }
            return StrongLayout(
                header = header,
                context = context,
                weightColumn = weight?.name,
                weightUnit = weight?.qualifier?.let(SourceWeightUnit::parse),
                distanceColumn = distance?.name,
                distanceUnit = distance?.qualifier?.let(SourceDistanceUnit::parse),
                durationColumn = (header.qualified(DURATION) ?: header.qualified(WORKOUT_DURATION))?.name,
            )
        }
    }
}

/** One pass over an export's rows, building the workouts as it goes. */
private class StrongReading(private val layout: StrongLayout) : RecordReading {

    private val names = SuffixedExerciseNames(STRONG_CATALOGUE_NAMES)
    private val exercises = HashMap<String, ImportedExercise>()
    private val workouts = LinkedHashMap<WorkoutKey, WorkoutDraft>()
    private var rows = 0

    override var setCount = 0
        private set

    override fun read(record: List<String>) {
        rows++
        val date = layout[record, DATE] ?: return
        val exerciseName = layout[record, EXERCISE_NAME] ?: return
        val key = WorkoutKey(layout[record, WORKOUT_NUMBER], date, layout[record, WORKOUT_NAME])
        val workout = workouts[key] ?: startWorkout(key) ?: return

        workout.durationSeconds = workout.durationSeconds ?: SourceValues.elapsedSeconds(
            layout[record, layout.durationColumn],
        )
        workout.notes = workout.notes ?: SourceValues.note(layout[record, WORKOUT_NOTES])

        val block = workout.blocks.lastOrNull()?.takeIf { it.exercise.name == exerciseName }
            ?: ExerciseDraft(exercises.getOrPut(exerciseName) { names.exercise(exerciseName) })
                .also(workout.blocks::add)
        val marker = layout[record, SET_ORDER]?.lowercase(Locale.ROOT)
        when (marker) {
            REST_TIMER -> SourceValues.elapsedSeconds(layout[record, SECONDS])?.let(block::restAfterLastSet)

            NOTE -> block.note(layout[record, NOTES])

            else -> {
                block.note(layout[record, NOTES])
                block.sets += set(record, marker?.let(SET_TYPES::get) ?: SetType.NORMAL, block.isAssisted)
                setCount++
            }
        }
    }

    override fun result(): ParseResult =
        if (workouts.isEmpty() && rows > 0) {
            ParseResult.Malformed("none of the export's $rows rows has a date and an exercise that can be read")
        } else {
            ParseResult.Parsed(ImportedHistory(workouts = workouts.values.map(WorkoutDraft::toWorkout)))
        }

    /** A new workout for [key], or null when its date does not read. */
    private fun startWorkout(key: WorkoutKey): WorkoutDraft? {
        val startedAt = SourceValues.localTimestamp(key.date, layout.zone) ?: return null
        return WorkoutDraft(startedAt, key.name).also { workouts[key] = it }
    }

    /** The set [record] describes, or one with nothing recorded when a figure in it is not a number. */
    private fun set(
        record: List<String>,
        type: SetType,
        assisted: Boolean,
    ): ImportedSet {
        val weightText = layout[record, layout.weightColumn].takeUnless { assisted }
        val repsText = layout[record, REPS]
        val distanceText = layout[record, layout.distanceColumn]
        val secondsText = layout[record, SECONDS]
        val weight = SourceValues.decimal(weightText)
        val reps = SourceValues.decimal(repsText)
        val distance = SourceValues.decimal(distanceText)
        val seconds = SourceValues.elapsedSeconds(secondsText)
        val unreadable = SourceValues.isUnread(weightText, weight) || SourceValues.isUnread(repsText, reps) ||
            SourceValues.isUnread(distanceText, distance) || SourceValues.isUnread(secondsText, seconds)
        if (unreadable) return ImportedSet(setType = type)

        return ImportedSet(
            setType = type,
            reps = reps?.roundToInt(),
            weight = weight?.let(layout.weightUnitOf(record)::toMilligrams),
            duration = seconds,
            distance = distance?.let(layout.distanceUnitOf(record)::toCentimetres),
            rpe = SourceValues.decimal(layout[record, RPE])?.let { (it * RPE_SCALE).roundToInt() },
        )
    }
}

/** What tells one workout's rows from another's. */
private data class WorkoutKey(
    val number: String?,
    val date: String,
    val name: String?,
)

private class WorkoutDraft(
    val startedAt: Long,
    val name: String?,
) {
    var durationSeconds: Long? = null
    var notes: String? = null
    val blocks = mutableListOf<ExerciseDraft>()

    fun toWorkout() =
        ImportedWorkout(
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            name = name,
            notes = notes,
            exercises = blocks.map(ExerciseDraft::toLine),
        )
}

private class ExerciseDraft(val exercise: ImportedExercise) {
    val sets = mutableListOf<ImportedSet>()

    /** Whether the exercise is an `(Assisted)` one, whose weight is a counterweight. */
    val isAssisted: Boolean = SuffixedExerciseNames.isAssisted(exercise.name)
    private val notes = LinkedHashSet<String>()

    fun note(text: String?) {
        SourceValues.note(text)?.let(notes::add)
    }

    /** A rest timer row: the rest after the set before it, if there is one to attach it to. */
    fun restAfterLastSet(seconds: Long) {
        if (sets.isNotEmpty()) sets[sets.lastIndex] = sets.last().copy(restAfter = seconds)
    }

    fun toLine() =
        ImportedWorkoutExercise(
            exercise = exercise,
            sets = sets.toList(),
            notes = notes.joinToString("\n").ifEmpty { null },
        )
}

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

/** `Set Order` values that are not a set, lowercased. */
private const val REST_TIMER = "rest timer"
private const val NOTE = "note"

/** `Set Order` values that mark a set's type, lowercased; a number is a working set. */
private val SET_TYPES = mapOf(
    "w" to SetType.WARMUP,
    "d" to SetType.DROP_SET,
    "f" to SetType.FAILURE,
)

/** Strong writes RPE as written (`8.5`); Titan stores it times ten. */
private const val RPE_SCALE = 10
