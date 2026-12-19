package com.titan.core.domain.importer.fitnotes

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.importer.ExerciseMatcher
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
import com.titan.core.domain.importer.SourceLengthUnit
import com.titan.core.domain.importer.SourceValues
import com.titan.core.domain.importer.SourceWeightUnit
import com.titan.core.domain.importer.SuffixedExerciseNames
import com.titan.core.domain.importer.csv.CsvHeader
import com.titan.core.domain.importer.csv.CsvReader
import com.titan.core.domain.importer.csv.QualifiedColumn
import com.titan.core.domain.importer.readAll
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.ExerciseType
import java.util.Locale
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Reads the two spreadsheets the FitNotes app exports from Settings › Spreadsheet Export: the workout log
 * (`FitNotes_Export.csv`) and the body tracker (`FitNotes_BodyTracker_Export.csv`).
 */
class FitNotesParser : HistoryParser {

    override fun parse(
        source: ImportSource,
        context: ImportContext,
    ): ParseResult =
        source.open().use { stream ->
            val reader = CsvReader.open(stream)
            val reading = reader.readHeader()?.let { header ->
                WorkoutLayout.of(header, reader.delimiter, context)?.let(::WorkoutReading)
                    ?: MeasurementLayout.of(header, reader.delimiter, context)?.let(::MeasurementReading)
            }
            reading?.readAll(reader, context) ?: ParseResult.NotRecognised
        }
}

// workouts

/** The columns one workout export has, and how its figures' units are known. */
private class WorkoutLayout(
    private val header: CsvHeader,
    private val delimiter: Char,
    val context: ImportContext,
    private val weights: List<QualifiedColumn>,
    val notesColumn: String?,
    private val unquotedColumns: List<String>,
) {
    operator fun get(
        record: List<String>,
        column: String?,
    ): String? = column?.let { header[record, it] }

    /**
     * [record] with free text the exporter split at a comma put back together: the first of [unquotedColumns] that,
     * given the surplus fields, leaves every figure on the row readable, else `Exercise`.
     */
    fun rejoined(record: List<String>): List<String> {
        if (record.size <= header.columns.size) return record
        return unquotedColumns.asSequence()
            .map { header.rejoined(record, it, delimiter) }
            .firstOrNull(::readable)
            ?: header.rejoined(record, EXERCISE, delimiter)
    }

    /** Whether every figure on [row] is blank or reads, as it does when each sits in its column. */
    private fun readable(row: List<String>): Boolean =
        weights.none { SourceValues.isUnreadableDecimal(header[row, it.name]) } &&
            listOf(REPS, DISTANCE).none { SourceValues.isUnreadableDecimal(header[row, it]) } &&
            header[row, DISTANCE_UNIT].let { it == null || SourceDistanceUnit.parse(it) != null } &&
            header[row, TIME].let { it == null || SourceValues.elapsedSeconds(it) != null }

    /** [record]'s weight, from the first weight column it filled, and that column. */
    fun weight(record: List<String>): Pair<String, QualifiedColumn>? =
        weights.firstNotNullOfOrNull { column -> header[record, column.name]?.let { it to column } }

    /**
     * The unit a weight in [column] on [record] is in: the header's, else the row's own, else the user's when neither
     * says. Null when what says it is not a unit.
     */
    fun weightUnit(
        record: List<String>,
        column: QualifiedColumn,
    ): SourceWeightUnit? {
        val label = column.qualifier ?: header[record, WEIGHT_UNIT] ?: return SourceWeightUnit.of(context.unitSystem)
        return SourceWeightUnit.parse(label)
    }

    /** The unit [record]'s distance is in: the row's own, else the user's. Null when it is not a unit. */
    fun distanceUnit(record: List<String>): SourceDistanceUnit? {
        val label = header[record, DISTANCE_UNIT] ?: return SourceDistanceUnit.of(context.unitSystem)
        return SourceDistanceUnit.parse(label)
    }

    companion object {

        /** The columns every FitNotes workout export has had, besides a weight column. */
        private val SIGNATURE = listOf(DATE, EXERCISE, CATEGORY, REPS)

        /** [header]'s layout, or null when it is not a FitNotes workout export's. */
        fun of(
            header: CsvHeader,
            delimiter: Char,
            context: ImportContext,
        ): WorkoutLayout? {
            val weights = header.qualifiedColumns(WEIGHT)
            if (!header.containsAll(SIGNATURE) || weights.isEmpty()) return null
            val notesColumn = listOf(COMMENT, NOTES).firstOrNull(header::contains)
            return WorkoutLayout(
                header,
                delimiter,
                context,
                weights,
                notesColumn,
                unquotedColumns = listOfNotNull(notesColumn.takeIf { KIND in header }, EXERCISE),
            )
        }
    }
}

/** One pass over a workout export's rows, building the workouts as it goes. */
private class WorkoutReading(private val layout: WorkoutLayout) : RecordReading {

    private val names = SuffixedExerciseNames(FITNOTES_CATALOGUE_NAMES)
    private val exercises = LinkedHashMap<String, ExerciseEvidence>()
    private val workouts = LinkedHashMap<Long, WorkoutDraft>()
    private var rows = 0

    override var setCount = 0
        private set

    override fun read(record: List<String>) {
        rows++
        val row = layout.rejoined(record)
        val startedAt = SourceValues.localDateAtNoon(layout[row, DATE], layout.context.zone) ?: return
        val exerciseName = layout[row, EXERCISE] ?: return
        val repsText = layout[row, REPS]
        val reps = SourceValues.decimal(repsText)

        val evidence = exercises.getOrPut(exerciseName) { ExerciseEvidence(exerciseName) }
        evidence.observe(layout, row, reps)
        workouts.getOrPut(startedAt) { WorkoutDraft(startedAt) }
            .sets(exerciseName) += set(row, repsText, reps, evidence.isAssisted)
        setCount++
    }

    override fun result(): ParseResult {
        if (workouts.isEmpty() && rows > 0) {
            return ParseResult.Malformed("none of the export's $rows rows has a date and an exercise that can be read")
        }
        val resolved = exercises.mapValues { (name, evidence) -> evidence.exercise(names.exercise(name)) }
        return ParseResult.Parsed(ImportedHistory(workouts = workouts.values.map { it.toWorkout(resolved) }))
    }

    /**
     * The set [row] describes, its [reps] read from [repsText] already, or one with nothing recorded when a figure is
     * not a number or a unit is not one.
     */
    private fun set(
        row: List<String>,
        repsText: String?,
        reps: Double?,
        assisted: Boolean,
    ): ImportedSet {
        val weight = layout.weight(row).takeUnless { assisted }
        val milligrams = weight?.let { (text, column) ->
            layout.weightUnit(row, column)?.let { unit -> SourceValues.decimal(text)?.let(unit::toMilligrams) }
        }
        val distance = layout[row, DISTANCE]
        val centimetres = distance?.let { text ->
            layout.distanceUnit(row)?.let { unit -> SourceValues.decimal(text)?.let(unit::toCentimetres) }
        }
        val time = layout[row, TIME]
        val seconds = SourceValues.elapsedSeconds(time)
        val unreadable = (weight != null && milligrams == null) || (distance != null && centimetres == null) ||
            (repsText != null && reps == null) || (time != null && seconds == null)
        if (unreadable) return ImportedSet()

        return ImportedSet(
            reps = reps?.roundToInt(),
            weight = milligrams,
            duration = seconds,
            distance = centimetres,
            notes = SourceValues.note(layout[row, layout.notesColumn]),
        )
    }
}

/**
 * What the rows naming the exercise called [name] say about it, across the whole file: the category it is filed under,
 * and which of the columns its type fills.
 */
private class ExerciseEvidence(name: String) {

    /** Whether the name says the weight is assistance, worked out once. */
    val isAssisted: Boolean = SuffixedExerciseNames.isAssisted(name)

    private var category: String? = null
    private var countsReps = false
    private var tracksDistance = false

    /** Takes in [row], whose `Reps` read as [reps]. */
    fun observe(
        layout: WorkoutLayout,
        row: List<String>,
        reps: Double?,
    ) {
        category = category ?: layout[row, CATEGORY]
        countsReps = countsReps || (reps != null && reps > 0)
        tracksDistance = tracksDistance || layout[row, DISTANCE] != null || layout[row, DISTANCE_UNIT] != null ||
            layout[row, KIND]?.lowercase(Locale.ROOT)?.contains(KIND_DISTANCE) == true
    }

    /** [named], with what the rows said about its muscle and its type. */
    fun exercise(named: ImportedExercise): ImportedExercise {
        val filed = category?.let(ExerciseMatcher::normalised)
        val endurance = !countsReps && (tracksDistance || filed == CARDIO)
        return named.copy(
            type = ExerciseType.ENDURANCE.takeIf { endurance },
            primaryMuscle = filed?.let(CATEGORY_MUSCLES::get),
        )
    }
}

private class WorkoutDraft(val startedAt: Long) {

    private val blocks = LinkedHashMap<String, MutableList<ImportedSet>>()

    /** The sets of [exerciseName] in this workout so far, which a new set is added to. */
    fun sets(exerciseName: String): MutableList<ImportedSet> = blocks.getOrPut(exerciseName, ::mutableListOf)

    fun toWorkout(exercises: Map<String, ImportedExercise>) =
        ImportedWorkout(
            startedAt = startedAt,
            exercises = blocks.map { (name, sets) -> ImportedWorkoutExercise(exercises.getValue(name), sets.toList()) },
        )
}

// measurements

/** The columns one body tracker export has. */
private class MeasurementLayout(
    private val header: CsvHeader,
    private val delimiter: Char,
    val context: ImportContext,
) {
    operator fun get(
        record: List<String>,
        column: String,
    ): String? = header[record, column]

    /** [record] with a measurement name the exporter split at a comma put back together. */
    fun rejoined(record: List<String>): List<String> = header.rejoined(record, MEASUREMENT, delimiter)

    companion object {

        private val SIGNATURE = listOf(DATE, TIME, MEASUREMENT, VALUE, UNIT)

        /** [header]'s layout, or null when it is not a FitNotes body tracker export's. */
        fun of(
            header: CsvHeader,
            delimiter: Char,
            context: ImportContext,
        ): MeasurementLayout? =
            if (header.containsAll(SIGNATURE)) MeasurementLayout(header, delimiter, context) else null
    }
}

/** What one of FitNotes' own measurements records, as a field of [BodyMeasurement]. */
private enum class Site {
    WEIGHT,
    BODY_FAT,
    NECK,
    SHOULDERS,
    CHEST,
    WAIST,
    HIPS,
    ARM,
    FOREARM,
    THIGH,
    CALF,
}

/** One pass over a body tracker export's rows. */
private class MeasurementReading(private val layout: MeasurementLayout) : RecordReading {

    private val entries = LinkedHashMap<Long, MeasurementDraft>()
    private val unreadableEntries = mutableListOf<BodyMeasurement>()
    private var rows = 0
    private var datedRows = 0

    override val setCount = 0

    override fun read(record: List<String>) {
        rows++
        val row = layout.rejoined(record)
        val takenAt = takenAt(row) ?: return
        datedRows++
        val site = layout[row, MEASUREMENT]?.let { SITES[ExerciseMatcher.normalised(it)] } ?: return
        val figure = figure(site, layout[row, VALUE], layout[row, UNIT])
        if (figure == null) {
            unreadableEntries += BodyMeasurement(createdAt = takenAt, updatedAt = takenAt)
        } else {
            entries.getOrPut(takenAt) { MeasurementDraft(takenAt) }.apply {
                record(site, figure)
                note(layout[row, COMMENT])
            }
        }
    }

    override fun result(): ParseResult =
        if (datedRows == 0 && rows > 0) {
            ParseResult.Malformed("none of the export's $rows rows has a date and time that can be read")
        } else {
            ParseResult.Parsed(
                ImportedHistory(
                    bodyMeasurements = entries.values.map(MeasurementDraft::toMeasurement) + unreadableEntries,
                ),
            )
        }

    /** When [row] was recorded: its date and wall-clock time, read in the user's zone. */
    private fun takenAt(row: List<String>): Long? =
        layout[row, DATE]?.let { date ->
            SourceValues.localTimestamp("$date ${layout[row, TIME].orEmpty()}", layout.context.zone)
        }

    /**
     * [value] in [site]'s unit in Titan — milligrams, tenths of a percent, millimetres — read in the unit [label]
     * names, or in the user's when it names none. Null when the value is not a number or the label not a unit [site] is
     * measured in.
     */
    private fun figure(
        site: Site,
        value: String?,
        label: String?,
    ): Long? {
        val number = SourceValues.decimal(value) ?: return null
        val system = layout.context.unitSystem
        return when (site) {
            Site.WEIGHT -> (label?.let(SourceWeightUnit::parse) ?: SourceWeightUnit.of(system).takeIf { label == null })
                ?.toMilligrams(number)

            Site.BODY_FAT -> (number * BODY_FAT_SCALE).roundToLong().takeIf { label == null || label == PERCENT }

            else -> (label?.let(SourceLengthUnit::parse) ?: SourceLengthUnit.of(system).takeIf { label == null })
                ?.toMillimetres(number)
        }
    }
}

/** The figures recorded at one moment, which become one [BodyMeasurement]. */
private class MeasurementDraft(private val takenAt: Long) {

    private val figures = HashMap<Site, Long>()
    private val notes = LinkedHashSet<String>()

    /** Keeps [figure] for [site]: the first weight or body fat recorded at this moment, and the larger circumference. */
    fun record(
        site: Site,
        figure: Long,
    ) {
        when (site) {
            Site.WEIGHT, Site.BODY_FAT -> figures.putIfAbsent(site, figure)
            else -> figures.merge(site, figure, ::maxOf)
        }
    }

    fun note(text: String?) {
        SourceValues.note(text)?.let(notes::add)
    }

    fun toMeasurement(): BodyMeasurement {
        fun int(site: Site): Int? = figures[site]?.coerceIn(Int.MIN_VALUE.toLong(), Int.MAX_VALUE.toLong())?.toInt()
        return BodyMeasurement(
            weight = figures[Site.WEIGHT],
            neck = int(Site.NECK),
            shoulders = int(Site.SHOULDERS),
            chest = int(Site.CHEST),
            waist = int(Site.WAIST),
            hips = int(Site.HIPS),
            arm = int(Site.ARM),
            forearm = int(Site.FOREARM),
            thigh = int(Site.THIGH),
            calf = int(Site.CALF),
            bodyFat = int(Site.BODY_FAT),
            notes = notes.joinToString("\n").ifEmpty { null },
            createdAt = takenAt,
            updatedAt = takenAt,
        )
    }
}

private const val DATE = "Date"
private const val EXERCISE = "Exercise"
private const val CATEGORY = "Category"
private const val WEIGHT = "Weight"
private const val WEIGHT_UNIT = "Weight Unit"
private const val REPS = "Reps"
private const val DISTANCE = "Distance"
private const val DISTANCE_UNIT = "Distance Unit"
private const val TIME = "Time"
private const val COMMENT = "Comment"
private const val NOTES = "Notes"
private const val KIND = "Kind"
private const val MEASUREMENT = "Measurement"
private const val VALUE = "Value"
private const val UNIT = "Unit"

/** The letter FitNotes for iOS writes in `Kind` for an exercise that records a distance. */
private const val KIND_DISTANCE = 'd'

/** FitNotes' cardio category, by [ExerciseMatcher.normalised] name. */
private const val CARDIO = "cardio"

/** The unit FitNotes writes beside a body fat figure. */
private const val PERCENT = "%"

/** FitNotes writes body fat in percent (`15.5`); Titan stores tenths of one. */
private const val BODY_FAT_SCALE = 10

/**
 * FitNotes categories that are one of Titan's muscle groups, by [ExerciseMatcher.normalised] name, to the group's
 * `muscle_group.name`.
 */
private val CATEGORY_MUSCLES: Map<String, String> = mapOf(
    "abs" to "ABDOMINALS",
    "abdominals" to "ABDOMINALS",
    "abductors" to "ABDUCTORS",
    "adductors" to "ADDUCTORS",
    "biceps" to "BICEPS",
    "calves" to "CALVES",
    "calf" to "CALVES",
    "chest" to "CHEST",
    "forearms" to "FOREARMS",
    "forearm" to "FOREARMS",
    "glutes" to "GLUTES",
    "gluteus" to "GLUTES",
    "hamstrings" to "HAMSTRINGS",
    "lats" to "LATS",
    "latissimus" to "LATS",
    "lower back" to "LOWER_BACK",
    "middle back" to "MIDDLE_BACK",
    "neck" to "NECK",
    "quadriceps" to "QUADRICEPS",
    "quads" to "QUADRICEPS",
    "shoulders" to "SHOULDERS",
    "traps" to "TRAPS",
    "trapezius" to "TRAPS",
    "triceps" to "TRICEPS",
)

/**
 * FitNotes' own measurements, by [ExerciseMatcher.normalised] name — which drops the `%` some versions put after "Body
 * Fat" and the parentheses around a side — to what each records.
 */
private val SITES: Map<String, Site> = mapOf(
    "bodyweight" to Site.WEIGHT,
    "body weight" to Site.WEIGHT,
    "body fat" to Site.BODY_FAT,
    "neck" to Site.NECK,
    "shoulders" to Site.SHOULDERS,
    "chest" to Site.CHEST,
    "waist" to Site.WAIST,
    "hips" to Site.HIPS,
    "upper arm left" to Site.ARM,
    "upper arm right" to Site.ARM,
    "forearm left" to Site.FOREARM,
    "forearm right" to Site.FOREARM,
    "thigh left" to Site.THIGH,
    "thigh right" to Site.THIGH,
    "calf left" to Site.CALF,
    "calf right" to Site.CALF,
)
