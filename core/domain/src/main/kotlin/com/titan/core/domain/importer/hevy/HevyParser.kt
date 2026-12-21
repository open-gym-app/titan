package com.titan.core.domain.importer.hevy

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.ExerciseMatcher
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.RecordReading
import com.titan.core.domain.importer.SourceDistanceUnit
import com.titan.core.domain.importer.SourceDurationUnit
import com.titan.core.domain.importer.SourceLengthUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.importer.csv.BodySite
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.Figure
import com.titan.core.domain.importer.csv.LineDraft
import com.titan.core.domain.importer.csv.OnePass
import com.titan.core.domain.importer.csv.SetColumns
import com.titan.core.domain.importer.csv.SetRowReading
import com.titan.core.domain.importer.csv.UnitColumn
import com.titan.core.domain.importer.csv.WorkoutDraft
import com.titan.core.domain.importer.csv.bodyMeasurement
import com.titan.core.domain.importer.csv.emptyMeasurement
import com.titan.core.domain.importer.csv.figure
import com.titan.core.domain.importer.csv.readCsv
import com.titan.core.domain.importer.csv.unitColumns
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.SetType
import java.util.Locale

/**
 * Reads the two files the Hevy app exports: the workouts (Settings › Export & Import Data › Export Workouts,
 * `workout_data.csv`; the website's is `workouts.csv`) and the body measurements (Export Measurements,
 * `measurement_data.csv`).
 */
class HevyParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        readCsv(source, context) { header ->
            val weights = header.unitColumns(WEIGHT, SourceWeightUnit::parse)
            when {
                header.containsAll(WORKOUT_SIGNATURE) -> OnePass(WorkoutReading(header, weights, context))

                header.containsAll(MEASUREMENT_SIGNATURE) && weights.isNotEmpty() ->
                    OnePass(MeasurementReading(header, weights, context))

                else -> null
            }
        }
}

/** One pass over a workout export's rows, building the workouts as it goes. */
private class WorkoutReading(
    private val header: CsvHeader,
    weights: List<UnitColumn<SourceWeightUnit>>,
    private val context: ImportContext,
) : SetRowReading(SuffixedExerciseNames(HEVY_CATALOGUE_NAMES), required = "a start time and an exercise") {

    private val sets = SetColumns(
        header = header,
        unitSystem = context.unitSystem,
        reps = REPS,
        weights = weights,
        distances = header.unitColumns(DISTANCE, SourceDistanceUnit::parse),
        duration = UnitColumn(DURATION_SECONDS, SourceDurationUnit.SECOND),
        rpe = RPE,
    )
    private var currentKey: WorkoutKey? = null
    private var current: WorkoutDraft<ImportedExercise>? = null

    /** The current workout's superset groups, by the id its rows give them. */
    private val supersets = HashMap<String, Int>()

    /** The `set_index` of the last set read. */
    private var lastSetIndex: Long? = null

    override val workouts = mutableListOf<WorkoutDraft<ImportedExercise>>()

    override fun readRow(record: List<String>) {
        val start = header[record, START_TIME] ?: return
        val exerciseName = header[record, EXERCISE_TITLE] ?: return
        val key = WorkoutKey(header[record, TITLE], start, header[record, END_TIME])
        if (key != currentKey) {
            currentKey = key
            current = startWorkout(key, record)?.also(workouts::add)
            supersets.clear()
        }
        val workout = current ?: return

        val setIndex = SourceValues.decimal(header[record, SET_INDEX])?.toLong()
        val superset = header[record, SUPERSET_ID]
        val line = workout.lines.lastOrNull()
            ?.takeIf { it.exercise.name == exerciseName && it.superset == superset && follows(setIndex) }
            ?: LineDraft(exercise(exerciseName), superset, supersetGroup(superset), isAssisted(exerciseName))
                .also(workout.lines::add)
                .also { lastSetIndex = null }
        lastSetIndex = setIndex ?: lastSetIndex
        line.notes.add(header[record, EXERCISE_NOTES])
        val type = header[record, SET_TYPE]?.lowercase(Locale.ROOT)?.let(SET_TYPES::get) ?: SetType.NORMAL
        line.addSet(sets.read(record, type, line.assisted))
    }

    /** A new workout for [key], or null when its start does not read. */
    private fun startWorkout(
        key: WorkoutKey,
        record: List<String>,
    ): WorkoutDraft<ImportedExercise>? {
        val startedAt = HevyTimestamps.parse(key.start, context.zone) ?: return null
        val finishedAt = HevyTimestamps.parse(key.end, context.zone)
        return WorkoutDraft<ImportedExercise>(
            startedAt = startedAt,
            name = key.title,
            durationSeconds = finishedAt?.takeIf { it > startedAt }?.let { (it - startedAt) / MILLIS_PER_SECOND },
        ).also { it.notes.add(header[record, DESCRIPTION]) }
    }

    /** Whether a set at [setIndex] can be the next one of the exercise the last set was of. */
    private fun follows(setIndex: Long?): Boolean {
        val previous = lastSetIndex
        return setIndex == null || previous == null || setIndex > previous
    }

    /** The superset group [id] is within the current workout, or null when it is in none. */
    private fun supersetGroup(id: String?): Int? =
        id?.let { text -> supersets.getOrPut(SourceValues.decimal(text)?.toString() ?: text) { supersets.size } }

    /** Whether the weight of the exercise called [name] is the assistance. */
    private fun isAssisted(name: String): Boolean =
        SuffixedExerciseNames.isAssisted(name) || ExerciseMatcher.normalised(name) in BAND_ASSISTED
}

/** What tells one workout's rows from the next one's. */
private data class WorkoutKey(
    val title: String?,
    val start: String,
    val end: String?,
)

/** One pass over a measurement export's rows. */
private class MeasurementReading(
    private val header: CsvHeader,
    private val weights: List<UnitColumn<SourceWeightUnit>>,
    private val context: ImportContext,
) : RecordReading {

    /** Each site's columns: one list per side it is measured on, with a column per unit. */
    private val sites: Map<BodySite, List<List<UnitColumn<SourceLengthUnit>>>> = SITE_COLUMNS.mapValues { (_, sides) ->
        sides.map { header.unitColumns(it, SourceLengthUnit::parse) }
    }
    private val measurements = mutableListOf<BodyMeasurement>()
    private var rows = 0
    private var datedRows = 0

    override val setCount = 0

    override fun read(record: List<String>) {
        rows++
        val takenAt = HevyTimestamps.parse(header[record, DATE], context.zone) ?: return
        datedRows++
        val weight = header.figure(record, weights) { figure, unit -> checkNotNull(unit).toMilligrams(figure) }
        val bodyFat = Figure.of(header[record, FAT_PERCENT], SourceValues::decimal)
        val sites = sites.mapValues { (_, sides) ->
            sides.map { columns ->
                header.figure(record, columns) { figure, unit -> checkNotNull(unit).toMillimetres(figure) }
            }
        }
        val figures = sites.values.flatten() + weight + bodyFat
        measurements += when {
            figures.all(Figure<*>::isBlank) -> return

            figures.any(Figure<*>::isUnreadable) -> emptyMeasurement(takenAt)

            else -> bodyMeasurement(
                takenAt = takenAt,
                weight = weight.value,
                bodyFat = bodyFat.value,
                millimetres = sites.mapValues { (_, sides) -> sides.mapNotNull(Figure<Long>::value).maxOrNull() },
            )
        }
    }

    override fun result(): ParseResult =
        if (datedRows == 0 && rows > 0) {
            ParseResult.Malformed("none of the export's $rows rows has a date that can be read")
        } else {
            ParseResult.Parsed(ImportedHistory(bodyMeasurements = measurements.toList()))
        }
}

/** The Hevy columns that measure each site: one, or a left and a right. */
private val SITE_COLUMNS: Map<BodySite, List<String>> = mapOf(
    BodySite.NECK to listOf("neck"),
    BodySite.SHOULDERS to listOf("shoulder"),
    BodySite.CHEST to listOf("chest"),
    BodySite.WAIST to listOf("waist"),
    BodySite.HIPS to listOf("hips"),
    BodySite.ARM to listOf("left_bicep", "right_bicep"),
    BodySite.FOREARM to listOf("left_forearm", "right_forearm"),
    BodySite.THIGH to listOf("left_thigh", "right_thigh"),
    BodySite.CALF to listOf("left_calf", "right_calf"),
)

private const val TITLE = "title"
private const val START_TIME = "start_time"
private const val END_TIME = "end_time"
private const val DESCRIPTION = "description"
private const val EXERCISE_TITLE = "exercise_title"
private const val SUPERSET_ID = "superset_id"
private const val EXERCISE_NOTES = "exercise_notes"
private const val SET_INDEX = "set_index"
private const val SET_TYPE = "set_type"
private const val WEIGHT = "weight"
private const val REPS = "reps"
private const val DISTANCE = "distance"
private const val DURATION_SECONDS = "duration_seconds"
private const val RPE = "rpe"
private const val DATE = "date"
private const val FAT_PERCENT = "fat_percent"

/** The columns every Hevy workout export has had, and nothing else has all of. */
private val WORKOUT_SIGNATURE = listOf(TITLE, START_TIME, EXERCISE_TITLE, SET_INDEX)

/** The columns of a Hevy measurement export, with a weight column in a unit. */
private val MEASUREMENT_SIGNATURE = listOf(DATE, FAT_PERCENT)

/** `set_type` values, lowercased. */
private val SET_TYPES = mapOf(
    "normal" to SetType.NORMAL,
    "warmup" to SetType.WARMUP,
    "dropset" to SetType.DROP_SET,
    "failure" to SetType.FAILURE,
)

/**
 * Hevy's assisted exercises whose names do not say "Assisted", by [ExerciseMatcher.normalised] name: its library logs a
 * band pull-up's band as assistance, like the machine's counterweight.
 */
private val BAND_ASSISTED = setOf(ExerciseMatcher.normalised("Pull Up (Band)"))

private const val MILLIS_PER_SECOND = 1_000L
