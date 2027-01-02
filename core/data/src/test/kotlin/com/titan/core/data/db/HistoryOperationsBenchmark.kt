package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.room.withTransaction
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.test.core.app.ApplicationProvider
import com.titan.core.data.mapper.WorkoutSetMapper
import com.titan.core.data.repository.BackupRepositoryImpl
import com.titan.core.data.repository.CollectedItemRepositoryImpl
import com.titan.core.data.repository.PantryRepositoryImpl
import com.titan.core.data.repository.PetRepositoryImpl
import com.titan.core.data.repository.ProgressionRepositoryImpl
import com.titan.core.data.repository.SessionDeletionRepositoryImpl
import com.titan.core.data.repository.SessionStateRepositoryImpl
import com.titan.core.domain.backup.ExportFormat
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ImportProgress
import com.titan.core.domain.fake.FakeInProgressSessionRepository
import com.titan.core.domain.fake.FakeTemplateDraftRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.RecordingBackgroundRestTimer
import com.titan.core.domain.fake.RecordingIdleSessionMonitor
import com.titan.core.domain.fake.RecordingReminderScheduler
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.ImportedWorkout
import com.titan.core.domain.importer.ImportedWorkoutExercise
import com.titan.core.domain.stats.TrainingWeek
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ConsistencyUseCase
import com.titan.core.domain.usecase.DeleteSessionUseCase
import com.titan.core.domain.usecase.ExportUseCase
import com.titan.core.domain.usecase.ImportUseCase
import com.titan.core.domain.usecase.LatestPersonalRecordUseCase
import com.titan.core.domain.usecase.PrDetectionUseCase
import com.titan.core.domain.usecase.VolumeTrendUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.Instant
import java.time.LocalDate
import kotlin.time.measureTime

/**
 * Writes the median, least and greatest time of every operation whose cost could grow with the history, at both of
 * [HistoryScales], on a database file, to `build/reports/history-operations/<scale>.tsv`. Runs only where the
 * environment sets `TITAN_BENCHMARK`.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class HistoryOperationsBenchmark {

    private var db: TitanDatabase? = null

    @Before
    fun skipUnlessAsked() {
        assumeTrue(System.getenv("TITAN_BENCHMARK") != null)
        disableDebugging()
    }

    /**
     * Stops coroutines naming the thread at every dispatch, and Android recording a stack trace for each cursor and
     * statement opened. Neither happens in an app.
     */
    private fun disableDebugging() {
        System.setProperty("kotlinx.coroutines.debug", "off")
        Class.forName("dalvik.system.CloseGuard").getMethod("setEnabled", Boolean::class.javaPrimitiveType)
            .invoke(null, false)
    }

    @After
    fun closeDatabase() {
        db?.close()
    }

    @Test
    fun `at the target scale`() = measure("target", HistoryScales.TARGET)

    @Test
    fun `at the stress scale`() = measure("stress", HistoryScales.STRESS)

    /** Runs every operation over a short history first, unreported, for the code to be compiled when it is timed. */
    private fun measure(
        scale: String,
        spec: HistorySpec,
    ) = runBlocking(Dispatchers.Default) {
        repeat(WARM_UP_ROUNDS) { round -> run(openDatabase("warm-up-$round.db"), WARM_UP, Report(scale)) }
        Report(scale).also { run(openDatabase("benchmark.db"), spec, it) }.write()
    }

    private suspend fun run(
        db: TitanDatabase,
        spec: HistorySpec,
        report: Report,
    ) {
        val history = WorkoutHistoryFixture(db).seed(spec)
        seedDrops(db, history.sessionIds)
        val operations = Operations(db, spec, history)
        operations.floors(report)
        operations.reads(report)
        operations.floorsOfReads(report)
        operations.writes(report)
    }

    /**
     * Opens a database an earlier connection created. The one that creates it caches a single compiled statement until
     * it closes, which an install meets on its first launch only.
     */
    private fun openDatabase(name: String): TitanDatabase {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun open() =
            Room.databaseBuilder(context, TitanDatabase::class.java, name)
                .addCallback(TitanDatabase.foreignKeysCallback)
                .addCallback(TitanDatabase.singleRowProgressCallback)
                .addCallback(TitanDatabase.trainingRollupCallback)
                .build()
        open().apply {
            openHelper.writableDatabase
            close()
        }
        db?.close()
        return open().also { db = it }
    }

    /** Three drops per session: two foods, every other one eaten, and a trophy or, every tenth time, an egg. */
    private fun seedDrops(
        db: TitanDatabase,
        sessionIds: List<Long>,
    ) {
        val foods = Collectibles.FOOD.map { it.id }
        val sql = db.openHelper.writableDatabase
        sql.beginTransaction()
        try {
            for (i in 0 until DROPS_PER_SESSION * sessionIds.size) {
                val id = i + 1
                val item = when {
                    i % DROPS_PER_SESSION != 0 -> foods[i % foods.size]
                    i % (DROPS_PER_SESSION * 10) == 0 -> Collectibles.PET_EGG.id
                    else -> "chalk_block"
                }
                sql.execSQL(
                    "INSERT INTO collected_item (id, collectible_id, source, acquired_at, session_id) " +
                        "VALUES (?, ?, ?, ?, ?)",
                    arrayOf<Any>(id, item, "session_finished", id * 1_000L, sessionIds[i / DROPS_PER_SESSION]),
                )
                if (i % DROPS_PER_SESSION == 1) {
                    sql.execSQL(
                        "INSERT INTO pet_feed (collected_item_id, pet_id, fed_at) VALUES (?, NULL, ?)",
                        arrayOf<Any>(id, id * 1_000L),
                    )
                }
            }
            sql.setTransactionSuccessful()
        } finally {
            sql.endTransaction()
        }
    }

    private companion object {
        const val DROPS_PER_SESSION = 3
        const val WARM_UP_ROUNDS = 3
        val WARM_UP = HistorySpec(sessionCount = 150, exercisesPerSession = 3, setsPerExercise = 4)
    }
}

/** What each operation took, in microseconds. */
private class Report(private val scale: String) {

    private val lines = mutableListOf<String>()

    /** Times [block] [samples] times after [warmUps] untimed runs, passing it the run's index. */
    suspend fun time(
        operation: String,
        samples: Int = 9,
        warmUps: Int = 3,
        block: suspend (run: Int) -> Unit,
    ) {
        repeat(warmUps) { block(it) }
        val micros = List(samples) { measureTime { block(warmUps + it) }.inWholeMicroseconds }.sorted()
        lines += "$scale\t$operation\t${micros[samples / 2]}\t${micros.first()}\t${micros.last()}"
    }

    fun write() {
        val directory = File("build/reports/history-operations").apply { mkdirs() }
        val header = "scale\toperation\tmedian_us\tleast_us\tgreatest_us"
        File(directory, "$scale.tsv").writeText((listOf(header) + lines).joinToString("\n", postfix = "\n"))
    }
}

private class Operations(
    private val db: TitanDatabase,
    private val spec: HistorySpec,
    private val history: SeededHistory,
) {

    private val preferences = FakeUserPreferencesRepository()
    private val firstFreeDay = WorkoutHistoryFixture.sessionEpochDay(spec.sessionCount) + 1
    private val stack = HistoryImportStack(db, preferences, Clock { (firstFreeDay + 100_000) * DAY_MILLIS })
    private val sessions = stack.sessions
    private val progression = ProgressionRepositoryImpl(db.workoutSetDao(), db.workoutSessionDao(), WorkoutSetMapper())
    private val everything =
        TrainingWeek.snap(LocalDate.ofEpochDay(0)..LocalDate.ofEpochDay(firstFreeDay))
    private val quarter =
        TrainingWeek.snap(LocalDate.ofEpochDay(firstFreeDay - 90)..LocalDate.ofEpochDay(firstFreeDay))

    /** The least any read can take: reads of nothing. */
    suspend fun floors(report: Report) {
        report.time("floor: observed read of an empty table", warmUps = FIRST_WARM_UPS) { db.tagDao().getAll().first() }
        report.time("floor: one-shot read of an empty table", warmUps = FIRST_WARM_UPS) {
            db.achievementDao().getAllIdsOnce()
        }
    }

    /** The least a write can take: a commit of one figure to a table with no index, trigger or observer. */
    private suspend fun floorOfWrite(report: Report) {
        val sql = db.openHelper.writableDatabase
        sql.execSQL("CREATE TABLE floor_rows (c0)")
        sql.execSQL("INSERT INTO floor_rows VALUES (-1)")
        report.time("floor: commit of one row") { run ->
            sql.execSQL("UPDATE floor_rows SET c0 = ?", arrayOf<Any>(run))
        }
        sql.execSQL("DROP TABLE floor_rows")
    }

    /** How many columns of the newest row of [rows] hold a value. */
    private fun figuresOf(rows: String): Int =
        db.query("SELECT * FROM $rows ORDER BY id DESC LIMIT 1", emptyArray()).use { cursor ->
            check(cursor.moveToFirst())
            (0 until cursor.columnCount).count { !cursor.isNull(it) }
        }

    /**
     * The least a read that answers with [rows] rows of [columns] figures can take: a read of nothing, [observed] or
     * one-shot, then those rows off a table that holds only them, unmapped.
     */
    suspend fun floorOfRead(
        report: Report,
        operation: String,
        rows: Int,
        columns: Int,
        observed: Boolean = true,
    ) {
        val sql = db.openHelper.writableDatabase
        val names = List(columns) { "c$it" }
        sql.execSQL("CREATE TABLE floor_rows (${names.joinToString()})")
        repeat(rows) { row ->
            sql.execSQL("INSERT INTO floor_rows VALUES (${names.joinToString { "${row * 1_000L}" }})")
        }
        report.time("floor of $operation ($rows x $columns)") {
            if (observed) db.tagDao().getAll().first() else db.achievementDao().getAllIdsOnce()
            db.query("SELECT * FROM floor_rows", emptyArray()).use { cursor ->
                while (cursor.moveToNext()) repeat(columns, cursor::getLong)
            }
        }
        sql.execSQL("DROP TABLE floor_rows")
    }

    suspend fun floorsOfReads(report: Report) {
        val exercise = history.exerciseIds.first()
        val last = history.sessionIds.last()
        val attempts = progression.getExerciseAttempts(exercise, everything).first().size
        val setFigures = figuresOf("workout_set")
        val recordFigures = figuresOf("personal_record")
        val weeks = progression.getWeeklyVolume(everything).first().size
        floorOfRead(report, "volume trend, all time", weeks, 2)
        floorOfRead(report, "consistency, all time", progression.getWeeklyTraining(everything).first().size, 3)
        floorOfRead(report, "muscles, all time", progression.getMuscleTraining(everything).first().size, 6)
        floorOfRead(report, "attempts, all time", attempts, 9)
        floorOfRead(report, "trained exercises", progression.getTrainedExercises().first().size, 4)
        val previous = sessions.getPreviousSets(last).first().values.sumOf { it.size }
        floorOfRead(report, "previous sets", previous, setFigures + 1)
        val recent = progression.getRecentPerformances(exercise, null, limit = 5).first()
        floorOfRead(report, "recent performances", recent.sumOf { it.sets.size }, setFigures)
        val sessionFigures = figuresOf("workout_session WHERE is_in_progress = 0")
        floorOfRead(report, "every session", sessions.getAll().first().size, sessionFigures)
        floorOfRead(report, "session totals", 60, 5)
        floorOfRead(report, "record badges", 60, 1)
        floorOfRead(report, "headings, a slice", 91, 4)
        floorOfRead(report, "headings, a search", spec.sessionCount, 4)
        floorOfRead(report, "headlines", stack.records.getHeadlineRecords().first().size, recordFigures)
        floorOfRead(report, "records first page", 20, recordFigures + 2, observed = false)
        floorOfRead(report, "pantry", Collectibles.FOOD.size, 5)
        val eggs = CollectedItemRepositoryImpl(db.collectedItemDao()).observeUnhatchedEggs().first().size
        floorOfRead(report, "eggs", eggs, 5)
    }

    suspend fun reads(report: Report) {
        listOf("all time" to everything, "a quarter" to quarter).forEach { (name, days) ->
            report.time("stats: volume trend, $name") { VolumeTrendUseCase(progression)(days).first() }
            report.time("stats: consistency, $name") { ConsistencyUseCase(progression)(days).first() }
            report.time("stats: muscles, $name") { progression.getMuscleTraining(days).first() }
            report.time("stats: training time, $name") { progression.getTrainingMillis(days).first() }
            report.time("stats: record tally, $name") { stack.records.getRecordTally(days).first() }
            report.time("exercise: attempts, $name") {
                progression.getExerciseAttempts(history.exerciseIds.first(), days).first()
            }
        }
        report.time("stats: first training day") { progression.getFirstTrainingDay().first() }
        report.time("exercise: trained exercises") { progression.getTrainedExercises().first() }
        report.time("exercise: set count") { progression.countExerciseSets(history.exerciseIds.first()).first() }
        report.time("exercise: recent performances") {
            progression.getRecentPerformances(history.exerciseIds.first(), null, limit = 5).first()
        }
        val today = (firstFreeDay - 1) * DAY_MILLIS
        report.time("home: this week's sessions") { sessions.getStartedSince(today - 7 * DAY_MILLIS).first() }
        db.openHelper.writableDatabase.apply {
            repeat(10) { execSQL("INSERT INTO workout_template (id, name) VALUES (${900 + it}, 'T$it')") }
            execSQL("UPDATE workout_session SET template_id = 900 + id % 10")
        }
        report.time("home: templates by last use") { sessions.getLastStartByTemplate().first() }
        report.time("home: has a history") { sessions.hasClosedSession().first() }
        report.time("sessions: every session") { sessions.getAll().first() }
        report.time("sessions: first slice, headings") {
            sessions.countClosed().first()
            val oldest = checkNotNull(sessions.getClosedStart(rank = 60).first())
            sessions.getHeadings(oldest - 31 * DAY_MILLIS, Long.MAX_VALUE).first()
        }
        val slice = history.sessionIds.takeLast(60)
        report.time("sessions: first slice, totals") { sessions.getTotals(slice).first() }
        report.time("sessions: first slice, record badges") {
            stack.records.observeSessionsWithRecords(slice).first()
        }
        report.time("sessions: every heading, for a search") {
            sessions.getHeadings(Long.MIN_VALUE, Long.MAX_VALUE).first()
        }
        report.time("sessions: one session") { sessions.getSetsForSession(history.sessionIds.last()).first() }
        report.time("session: previous sets") { sessions.getPreviousSets(history.sessionIds.last()).first() }
        report.time("records: first page") { stack.records.getRecordsPage(type = null, offset = 0, limit = 20) }
        report.time("records: latest") { LatestPersonalRecordUseCase(stack.records)().first() }
        report.time("records: headlines") { stack.records.getHeadlineRecords().first() }
        report.time("titan: pantry") { PantryRepositoryImpl(db).observePantry().first() }
        report.time("titan: eggs") { CollectedItemRepositoryImpl(db.collectedItemDao()).observeUnhatchedEggs().first() }
    }

    suspend fun writes(report: Report) {
        val performed = sessions.getExercises(history.sessionIds.last()).first().first()
        val open = db.sessionExerciseDao().insert(
            sessionExercise(checkNotNull(history.activeSessionId), performed.exerciseId, position = 0),
        )
        val template = sessions.getSets(performed.id).first().first().copy(sessionExerciseId = open)
        floorOfWrite(report)
        val logged = mutableListOf<Long>()
        report.time("set: log") { run -> logged += sessions.insertSet(template.copy(id = 0, setNumber = 100 + run)) }
        report.time("set: edit") { run ->
            sessions.updateSet(
                template.copy(id = logged[run], setNumber = 100, reps = run + 1),
            )
        }
        report.time("set: delete") { run -> sessions.deleteSet(logged[run]) }

        val egg = CollectedItemRepositoryImpl(db.collectedItemDao()).observeUnhatchedEggs().first().first()
        PetRepositoryImpl(db.petDao()).hatch(egg.id, speciesId = "iron_cub", hatchedAt = egg.acquiredAt)
        report.time("session: finish cascade") { run ->
            val progression = stack.pipeline(
                history.sessionIds[spec.sessionCount - 1 - run],
                Instant.ofEpochMilli(firstFreeDay * DAY_MILLIS),
            )
            assertTrue("${progression.failures}", progression.failures.isEmpty())
            assertTrue("the titan did not grow", progression.pet != null)
        }
        deletions(report)
        backup(report)
        import(report)
    }

    /**
     * Times deletes of sessions that each hold a record of every exercise they performed. Leaves the history without
     * most of its records.
     */
    private suspend fun deletions(report: Report) {
        val detect = PrDetectionUseCase(sessions, stack.exercises, stack.records, preferences)
        val delete = DeleteSessionUseCase(
            sessions,
            SessionDeletionRepositoryImpl(db),
            detect,
            healthConnectSync = null,
        )
        val sql = db.openHelper.writableDatabase
        sql.execSQL("DELETE FROM personal_record")
        history.sessionIds.takeLast(20).asReversed().forEach { detect(it) }
        report.time("session: delete the newest", samples = 5) { run ->
            delete(history.sessionIds[spec.sessionCount - 1 - run]).getOrThrow()
        }
        sql.execSQL("DELETE FROM personal_record")
        history.sessionIds.take(20).forEach { detect(it) }
        report.time("session: delete the oldest", samples = 5, warmUps = 1) { run ->
            delete(history.sessionIds[run]).getOrThrow()
        }
        val exercises = history.exerciseIds.take(spec.exercisesPerSession).joinToString()
        report.time("floor of delete the oldest, its exercises' sets read", samples = 5) {
            readRaw(
                "SELECT ws.id, ws.reps, ws.weight, ws.duration, ws.distance, ws.completed_at FROM session_exercise se " +
                    "JOIN workout_set ws ON ws.session_exercise_id = se.id WHERE se.exercise_id IN ($exercises)",
            )
        }
    }

    private suspend fun backup(report: Report) {
        val repository = BackupRepositoryImpl(db, Dispatchers.IO)
        val file = File.createTempFile("benchmark", ".json")
        val export = ExportUseCase(repository, preferences)
        report.time("backup: export", samples = 3, warmUps = 1) {
            file.bufferedWriter().use { out -> export({ chunk -> out.write(chunk) }, "benchmark").last() }
        }
        val restore = ImportUseCase(
            backupRepository = repository,
            userPreferencesRepository = preferences,
            inProgressSessionRepository = FakeInProgressSessionRepository(),
            templateDraftRepository = FakeTemplateDraftRepository(),
            sessionStateRepository = SessionStateRepositoryImpl(),
            backgroundRestTimer = RecordingBackgroundRestTimer(),
            idleSessionMonitor = RecordingIdleSessionMonitor(),
            reminderScheduler = RecordingReminderScheduler(),
        )
        report.time("backup: restore", samples = 3, warmUps = 1) {
            val outcome = restore(ImportSource { file.inputStream() }).last()
            assertTrue("$outcome", outcome is ImportProgress.Complete)
        }
        report.time("floor of restore, parsing the file", samples = 3, warmUps = 1) {
            assertTrue(ExportFormat.decode(ImportSource { file.inputStream() }) is ExportFormat.Decoded.Success)
        }
        val document = file.readText()
        report.time("floor of export, every row read", samples = 3, warmUps = 1) {
            db.withTransaction { BackupTable.entries.forEach(::readRaw) }
        }
        report.time("floor of export, writing the file", samples = 3, warmUps = 1) { file.writeText(document) }
        file.delete()
        floorOfRestore(report)
    }

    /** Replaces every row a restore writes with a copy of itself, which leaves the history and its rollup as they were. */
    private suspend fun floorOfRestore(report: Report) {
        val sql = db.openHelper.writableDatabase
        val tables = BackupTable.entries.map { it.tableName }
        tables.forEach { sql.execSQL("CREATE TEMP TABLE `copy_$it` AS SELECT * FROM `$it`") }
        report.time("floor of restore, every row replaced", samples = 3, warmUps = 1) {
            db.withTransaction {
                TrainingRollup.suspend(sql)
                BackupTable.DELETE_ORDER.forEach { sql.execSQL("DELETE FROM `${it.tableName}`") }
                tables.forEach { sql.execSQL("INSERT INTO `$it` SELECT * FROM `copy_$it`") }
                TrainingRollup.install(sql)
            }
        }
        tables.forEach { sql.execSQL("DROP TABLE `copy_$it`") }
    }

    /** Reads every column of every row of [table], and keeps none. */
    private fun readRaw(table: BackupTable) {
        var last = Long.MIN_VALUE
        do {
            val rows = readRaw("SELECT rowid, * FROM `${table.tableName}` WHERE rowid > $last LIMIT $PAGE") {
                last = it
            }
        } while (rows == PAGE)
    }

    private fun readRaw(
        sql: String,
        onKey: (Long) -> Unit = {},
    ): Int =
        db.query(sql, emptyArray()).use { cursor ->
            while (cursor.moveToNext()) {
                onKey(cursor.getLong(0))
                for (column in 1 until cursor.columnCount) cursor.getLong(column)
            }
            cursor.count
        }

    /** Copies the last [IMPORTED] sessions, their exercises and their sets into `latest_` tables. */
    private fun copyLatest(sql: SupportSQLiteDatabase) {
        sql.execSQL(
            "CREATE TEMP TABLE latest_workout_session AS SELECT * FROM workout_session ORDER BY id DESC LIMIT $IMPORTED",
        )
        sql.execSQL(
            "CREATE TEMP TABLE latest_session_exercise AS SELECT * FROM session_exercise " +
                "WHERE session_id IN (SELECT id FROM latest_workout_session)",
        )
        sql.execSQL(
            "CREATE TEMP TABLE latest_workout_set AS SELECT * FROM workout_set " +
                "WHERE session_exercise_id IN (SELECT id FROM latest_session_exercise)",
        )
    }

    /** Inserts what [copyLatest] kept once more per run, under new ids. Leaves the rollup's triggers off. */
    private suspend fun floorOfImport(report: Report) {
        val sql = db.openHelper.writableDatabase
        copyLatest(sql)
        val inserts = mapOf(
            "workout_session" to listOf("id"),
            "session_exercise" to listOf("id", "session_id"),
            "workout_set" to listOf("id", "session_exercise_id"),
        ).map { (table, shifted) ->
            val columns = sql.query("SELECT * FROM $table LIMIT 0").use { it.columnNames.toList() }
            val values = columns.joinToString { if (it in shifted) "$it + ?1" else it }
            "INSERT INTO $table SELECT $values FROM latest_$table"
        }
        TrainingRollup.suspend(sql)
        report.time("floor of import, $IMPORTED workouts inserted") { run ->
            val shift = arrayOf<Any>((run + 1) * 1_000_000_000L)
            db.withTransaction { inserts.forEach { sql.execSQL(it, shift) } }
        }
    }

    private suspend fun import(report: Report) {
        val bench = ImportedExercise(name = "bench press")
        val histories = List(4) { run ->
            val workouts = List(IMPORTED) { index ->
                val lines = ImportedWorkoutExercise(
                    bench,
                    List(10) { set -> ImportedSet(reps = 5, weight = 100_000_000L + set) },
                )
                ImportedWorkout(
                    startedAt = (firstFreeDay + run * IMPORTED + index) * DAY_MILLIS,
                    durationSeconds = 3_600,
                    exercises = listOf(lines),
                )
            }
            ImportedHistory(workouts = workouts)
        }
        report.time("import: $IMPORTED workouts", samples = 3, warmUps = 1) { run ->
            val outcome = stack.importHistory(histories[run]).last()
            assertTrue("$outcome", outcome is HistoryImportProgress.Complete)
        }
        floorOfImport(report)
    }

    private companion object {
        const val DAY_MILLIS = 86_400_000L
        const val IMPORTED = 200
        const val PAGE = 500

        /** The untimed runs of what is timed first on a database just seeded. */
        const val FIRST_WARM_UPS = 100
    }
}
