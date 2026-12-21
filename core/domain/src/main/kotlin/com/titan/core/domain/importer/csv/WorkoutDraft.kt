package com.titan.core.domain.importer.csv

import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.ImportedWorkout
import com.titan.core.domain.importer.ImportedWorkoutExercise
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.RecordReading
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SuffixedExerciseNames

/** A workout as its rows are read, its exercises told apart by an [E]. */
internal class WorkoutDraft<E>(
    private val startedAt: Long,
    var name: String? = null,
    var durationSeconds: Long? = null,
) {
    val notes = NoteLines()
    val lines = mutableListOf<LineDraft<E>>()
    var calories: Int? = null
    var rating: Int? = null

    /** The workout, each line's exercise as [exercise] answers it. */
    fun toWorkout(exercise: (E) -> ImportedExercise) =
        ImportedWorkout(
            startedAt = startedAt,
            durationSeconds = durationSeconds,
            name = name,
            notes = notes.joined(),
            exercises = lines.map { it.toLine(exercise(it.exercise)) },
            calories = calories,
            rating = rating,
        )
}

/**
 * One exercise of a workout as its rows are read.
 *
 * @property superset the superset its rows name, as they name it, or null.
 * @property assisted whether its weight is a counterweight.
 */
internal class LineDraft<E>(
    val exercise: E,
    val superset: String? = null,
    private val supersetGroup: Int? = null,
    val assisted: Boolean = false,
) {
    val sets = mutableListOf<ImportedSet>()
    val notes = NoteLines()

    fun toLine(exercise: ImportedExercise) =
        ImportedWorkoutExercise(
            exercise = exercise,
            sets = sets.toList(),
            notes = notes.joined(),
            supersetGroup = supersetGroup,
        )
}

/** Notes in the order they were read, each kept once. */
internal class NoteLines {

    private val lines = LinkedHashSet<String>()

    val isEmpty: Boolean get() = lines.isEmpty()

    fun add(text: String?) {
        SourceValues.note(text)?.let(lines::add)
    }

    /** The notes, one a line, or null when there are none. */
    fun joined(): String? = lines.joinToString("\n").ifEmpty { null }
}

/**
 * One pass over an export with a row per set, building the workouts as it goes.
 *
 * @param required what a row has to have to be read, for the reason given when no row does.
 */
internal abstract class SetRowReading(
    private val names: SuffixedExerciseNames,
    private val required: String,
) : RecordReading {

    private val exercises = HashMap<String, ImportedExercise>()
    private var rows = 0

    final override var setCount = 0
        private set

    /** The workouts the rows read so far describe. */
    protected abstract val workouts: Collection<WorkoutDraft<ImportedExercise>>

    protected abstract fun readRow(record: List<String>)

    final override fun read(record: List<String>) {
        rows++
        readRow(record)
    }

    /** The exercise the source calls [name], one for every row that names it. */
    protected fun exercise(name: String): ImportedExercise = exercises.getOrPut(name) { names.exercise(name) }

    protected fun LineDraft<*>.addSet(set: ImportedSet) {
        sets += set
        setCount++
    }

    final override fun result(): ParseResult =
        if (workouts.isEmpty() && rows > 0) {
            ParseResult.Malformed("none of the export's $rows rows has $required that can be read")
        } else {
            ParseResult.Parsed(ImportedHistory(workouts = workouts.map { draft -> draft.toWorkout { it } }))
        }
}
