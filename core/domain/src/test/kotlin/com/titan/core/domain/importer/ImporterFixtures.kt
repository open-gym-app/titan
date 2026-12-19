package com.titan.core.domain.importer

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.UnitSystem
import java.io.File
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * What every parser's tests share: the sample exports under `src/test/resources/importer/`, the contexts a parse runs
 * in, the engine's own way of running a parser, and the catalogue and muscle groups a fresh install has, to plan a
 * parsed history against.
 */
object ImporterFixtures {

    /** A user in UTC who chose kilograms: the context most tests want. */
    val METRIC_UTC = ImportContext(zone = ZoneOffset.UTC, unitSystem = UnitSystem.METRIC)

    /** The same user, had they chosen pounds and miles. */
    val IMPERIAL_UTC = ImportContext(zone = ZoneOffset.UTC, unitSystem = UnitSystem.IMPERIAL)

    /** A context in [zone], by its IANA id. */
    fun context(
        zone: String,
        unitSystem: UnitSystem = UnitSystem.METRIC,
    ) = ImportContext(zone = ZoneId.of(zone), unitSystem = unitSystem)

    /** The sample at `importer/[path]` in the test resources, opened afresh on every read. */
    fun resource(path: String): ImportSource {
        val location = "/importer/$path"
        checkNotNull(ImporterFixtures::class.java.getResource(location)) { "no test resource at $location" }
        return ImportSource { checkNotNull(ImporterFixtures::class.java.getResourceAsStream(location)) }
    }

    /**
     * The file called [name] in the repository's `docs/`, opened afresh on every read: the example files
     * `docs/import-csv.md` offers users, which are tested as they are published.
     */
    fun document(name: String): ImportSource {
        val file = File(DOCS, name)
        check(file.isFile) { "no document at $file" }
        return ImportSource { file.inputStream() }
    }

    /** Every sample but those of [format], by path, the plain CSV files `docs/` publishes among the plain ones. */
    fun samplesOutside(format: String): Map<String, ImportSource> {
        val published = listOf("import-csv-workouts.csv", "import-csv-measurements.csv")
        val samples = SAMPLES.walk().filter(File::isFile).map { it.relativeTo(SAMPLES).path }.toList()
        check(samples.isNotEmpty()) { "no samples under $SAMPLES" }
        return samples.filterNot { it.startsWith("$format/") }.associateWith(::resource) +
            published.filter { format != "plain" }.associateWith(::document)
    }

    /** [text] as the UTF-8 bytes of a file, for the cases too small to be worth one. */
    fun text(text: String): ImportSource = bytes(text.toByteArray(Charsets.UTF_8))

    /** [bytes] as a file. */
    fun bytes(bytes: ByteArray): ImportSource = ImportSource { bytes.inputStream() }

    /** What [parser] answers for [source], run as the engine runs it. */
    fun read(
        parser: HistoryParser,
        source: ImportSource,
        context: ImportContext = METRIC_UTC,
    ): ParseResult =
        when (val outcome = parser.parseSafely(source, context, MAX_SOURCE_BYTES)) {
            is ParseOutcome.Read -> outcome.result
            else -> throw AssertionError("the engine refused the file before the parser answered: $outcome")
        }

    /** The history [parser] reads from [source], failing the test if it reads none. */
    fun parsed(
        parser: HistoryParser,
        source: ImportSource,
        context: ImportContext = METRIC_UTC,
    ): ImportedHistory =
        when (val result = read(parser, source, context)) {
            is ParseResult.Parsed -> result.history
            else -> throw AssertionError("expected a parsed history, got $result")
        }

    /**
     * Every exercise the seed puts on a fresh install, as `exercises.sql` in `:core:data` writes it, with its real id,
     * name, logging type and equipment.
     */
    val catalogue: List<Exercise> by lazy(::readCatalogue)

    /** Every muscle group the seed puts on a fresh install, read from `exercises.sql` like [catalogue]. */
    val muscleGroups: List<MuscleGroup> by lazy(::readMuscleGroups)

    /** The device a fresh install is: the seeded catalogue and muscle groups, nothing logged, and [nowMillis]. */
    fun freshInstall(nowMillis: Long) =
        ImportBaseline(
            exercises = catalogue,
            muscleGroups = muscleGroups,
            sessionStarts = emptySet(),
            measurementTimes = emptySet(),
            templates = emptyList(),
            nowMillis = nowMillis,
        )

    /** The sample exports, a directory per format, from this module's directory. */
    private val SAMPLES = File("src/test/resources/importer")

    /** The seed, from this module's directory. */
    private val SEED = File("../data/src/main/assets/seed/exercises.sql")

    /** The repository's `docs/`, from this module's directory, as [SEED] is found. */
    private val DOCS = File("../../docs")

    /** One exercise row's leading columns: `(id, 'name', 'TYPE', 'DISCIPLINE', 'EQUIPMENT'`. */
    private val EXERCISE_ROW = Regex("\\((\\d+), '((?:[^']|'')*)', '([A-Z_]+)', '[A-Z_]+', '([A-Z_]+)'")
    private val DECLARED_COUNT = Regex("-- (\\d+) exercises")

    /** One muscle group row: `(id, 'NAME')`. */
    private val MUSCLE_GROUP_ROW = Regex("\\((\\d+), '([A-Z_]+)'\\)")

    private fun readCatalogue(): List<Exercise> {
        val sql = SEED.readText()
        val rows = sql.lineSequence()
            .filter { it.startsWith("INSERT OR IGNORE INTO exercise (") }
            .flatMap { EXERCISE_ROW.findAll(it) }
            .map { row ->
                val columns = row.groupValues
                Exercise(
                    id = columns[1].toLong(),
                    name = columns[2].replace("''", "'"),
                    type = ExerciseType.valueOf(columns[3]),
                    equipmentType = EquipmentType.valueOf(columns[4]),
                )
            }
            .toList()
        val declared = DECLARED_COUNT.find(sql)?.groupValues?.get(1)?.toInt()
        check(rows.size == declared) { "read ${rows.size} exercises from $SEED, which declares $declared" }
        return rows
    }

    private fun readMuscleGroups(): List<MuscleGroup> {
        val rows = SEED.readText().lineSequence()
            .filter { it.startsWith("INSERT OR IGNORE INTO muscle_group (") }
            .flatMap { MUSCLE_GROUP_ROW.findAll(it) }
            .map { row -> MuscleGroup(id = row.groupValues[1].toLong(), name = row.groupValues[2]) }
            .toList()
        check(rows.isNotEmpty()) { "read no muscle groups from $SEED" }
        return rows
    }
}
