package com.titan.core.data.db

import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.fake.aMeasurement
import com.titan.core.domain.importer.HistoryImportError
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.HistoryImportReport
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportedExercise
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ImportedSet
import com.titan.core.domain.importer.ImportedTemplate
import com.titan.core.domain.importer.ImportedTemplateExercise
import com.titan.core.domain.importer.ImportedWorkout
import com.titan.core.domain.importer.ImportedWorkoutExercise
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.takeWhile
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.ZoneOffset

/** The import engine over the database it writes to, with the completion pipeline it shares with a finished workout. */
class HistoryImportCascadeTest : RoomTestBase() {

    private val preferences = FakeUserPreferencesRepository()

    private val stack by lazy { HistoryImportStack(db, preferences, Clock { NOW }) }

    private val sessions get() = stack.sessions

    private val records get() = stack.records

    private val importHistory get() = stack.importHistory

    private var benchId = 0L

    @Before
    fun seedCatalogue() =
        runBlocking {
            benchId = db.exerciseDao().insert(exercise(name = "Bench Press"))
            db.muscleGroupDao().insertAll(listOf(muscleGroup(name = "CHEST")))
            Unit
        }

    private val bench = ImportedExercise(name = "bench press")

    private fun benchWorkout(
        day: Long,
        weight: Long,
    ) = ImportedWorkout(
        startedAt = day * DAY,
        durationSeconds = 3_600,
        name = "Push",
        exercises = listOf(
            ImportedWorkoutExercise(bench, sets = List(3) { ImportedSet(reps = 5, weight = weight) }),
        ),
    )

    /** A bench workout [minutes] into [day] that lasts [length] minutes, one set of five for each of [kilograms]. */
    private fun timedWorkout(
        day: Long,
        length: Long,
        kilograms: List<Long>,
        minutes: Long = 0,
    ) = ImportedWorkout(
        startedAt = day * DAY + minutes * MINUTE,
        durationSeconds = length * 60,
        name = "Push",
        exercises = listOf(
            ImportedWorkoutExercise(bench, sets = kilograms.map { ImportedSet(reps = 5, weight = it * 1_000_000) }),
        ),
    )

    @Test
    fun `a lift below the best on file is no record, whatever overlapping workouts were imported`() =
        runBlocking {
            import(
                ImportedHistory(
                    workouts = listOf(
                        timedWorkout(day = 1, length = 60, kilograms = listOf(50, 50, 50)),
                        timedWorkout(day = 10, length = 120, kilograms = listOf(110, 60, 60, 60)),
                        timedWorkout(day = 10, minutes = 40, length = 30, kilograms = listOf(100)),
                        timedWorkout(day = 12, length = 60, kilograms = listOf(105)),
                    ),
                ),
            )

            val weights = records.getRecordsForExercise(benchId).first()
                .filter { it.type == PrType.MAX_WEIGHT }
                .map { it.weight }

            assertEquals(setOf(50_000_000L, 100_000_000L, 110_000_000L), weights.toSet())
            assertEquals(110_000_000L, records.getHeadlineRecords().first().getValue(benchId).weight)
        }

    private suspend fun import(history: ImportedHistory): List<HistoryImportProgress> = importHistory(history).toList()

    private fun List<HistoryImportProgress>.report(): HistoryImportReport =
        (last() as HistoryImportProgress.Complete).report

    private suspend fun totalXp(): Long = db.userProgressDao().observe().first()?.totalXp ?: 0L

    @Test
    fun `an imported history lands as finished sessions and pays as if it had been logged`() =
        runBlocking {
            val fly = ImportedExercise(name = "Cable Fly", primaryMuscle = "chest")
            val history = ImportedHistory(
                workouts = listOf(
                    benchWorkout(day = 1, weight = KG_100).copy(calories = 480, rating = 4),
                    benchWorkout(day = 8, weight = KG_110).let { workout ->
                        workout.copy(
                            exercises = workout.exercises + ImportedWorkoutExercise(
                                fly,
                                listOf(ImportedSet(reps = 12)),
                            ),
                        )
                    },
                ),
                templates = listOf(
                    ImportedTemplate("Push", listOf(ImportedTemplateExercise(bench, listOf(PlannedSet(reps = 5))))),
                ),
                bodyMeasurements = listOf(
                    BodyMeasurement(weight = 80_000_000, neck = 390, calf = 385, createdAt = DAY, updatedAt = DAY),
                ),
            )

            val progress = import(history)
            val report = progress.report()

            assertEquals(
                listOf(
                    HistoryImportProgress.Reading,
                    HistoryImportProgress.Writing(0, 2),
                    HistoryImportProgress.Writing(1, 2),
                    HistoryImportProgress.Writing(2, 2),
                ),
                progress.dropLast(1),
            )
            assertEquals(2, report.workoutsImported)
            assertEquals(7, report.setsImported)
            assertEquals(1, report.exercisesMatched)
            assertEquals(1, report.exercisesCreated)
            assertEquals(1, report.templatesImported)
            assertEquals(1, report.measurementsImported)

            val stored = sessions.getAll().first()
            assertEquals(2, stored.size)
            assertEquals(480 to 4, stored.minBy { it.createdAt }.let { it.calories to it.rating })
            assertTrue(stored.all { !it.isInProgress && it.completedAt != null })
            assertEquals(1, countRows("exercise_muscle_group"))
            val measured = db.bodyMeasurementDao().getAll().first().single()
            assertEquals(390 to 385, measured.neck to measured.calf)

            val heaviest = records.getRecordsForExercise(benchId).first().filter { it.type == PrType.MAX_WEIGHT }
            assertEquals(listOf(KG_110, KG_100), heaviest.map { it.weight })

            assertTrue(report.xpEarned > 0)
            assertEquals(report.xpEarned, totalXp())
            assertEquals(2, countRows("session_xp_claim"))
            assertEquals(report.achievementsUnlocked, countRows("achievement"))
            assertEquals(report.questsCompleted, countRows("quest_completion"))
        }

    @Test
    fun `an import whose awards are refused together is a failure with nothing written`() =
        runBlocking {
            refuseCombinedAwards(db)

            val outcome = import(ImportedHistory(workouts = listOf(benchWorkout(day = 1, weight = KG_100)))).last()

            assertTrue("$outcome", outcome is HistoryImportProgress.Failed)
            assertEquals(0, countRows("workout_session"))
        }

    @Test
    fun `an import whose transaction is rolled back under it writes nothing after`() =
        runBlocking {
            rollBackOnFirstRecord(db)

            val outcome = import(ImportedHistory(workouts = listOf(benchWorkout(day = 1, weight = KG_100)))).last()

            assertTrue("$outcome", outcome is HistoryImportProgress.Failed)
            assertEquals(0, countRows("workout_session"))
            assertEquals(null, db.userProgressDao().getOnce())
        }

    @Test
    fun `importing the same history twice writes it once and pays once`() =
        runBlocking {
            val history = ImportedHistory(
                workouts = listOf(benchWorkout(day = 1, weight = KG_100), benchWorkout(day = 3, weight = KG_110)),
            )
            import(history)
            val xp = totalXp()

            val again = import(history).report()

            assertEquals(0, again.workoutsImported)
            assertEquals(2, again.skipped.duplicateWorkouts)
            assertEquals(2, countRows("workout_session"))
            assertEquals(xp, totalXp())
        }

    @Test
    fun `a history older than the device's re-derives the device's records in the order they happened`() =
        runBlocking {
            import(ImportedHistory(workouts = listOf(benchWorkout(day = 20, weight = KG_100))))
            val xp = totalXp()

            val older = import(ImportedHistory(workouts = listOf(benchWorkout(day = 5, weight = KG_110)))).report()

            val heaviest = records.getRecordsForExercise(benchId).first().filter { it.type == PrType.MAX_WEIGHT }
            assertEquals(listOf(KG_110), heaviest.map { it.weight })
            assertEquals(5 * DAY, heaviest.single().achievedAt / DAY * DAY)

            assertEquals(xp + older.xpEarned, totalXp())
            assertEquals(2, countRows("session_xp_claim"))
        }

    @Test
    fun `a cancelled import leaves nothing behind`() =
        runBlocking {
            val history = ImportedHistory(
                workouts = listOf(benchWorkout(day = 1, weight = KG_100), benchWorkout(day = 2, weight = KG_110)),
                bodyMeasurements = listOf(aMeasurement(weight = 80_000_000, createdAt = DAY)),
            )

            importHistory(history).takeWhile { it !is HistoryImportProgress.Writing || it.workoutsWritten < 1 }.toList()

            assertEquals(0, countRows("workout_session"))
            assertEquals(0, countRows("body_measurement"))
            assertEquals(0, countRows("personal_record"))
            assertEquals(0, countRows("user_progress"))
        }

    @Test
    fun `an import into a long history leaves the rollup computed from nothing`() =
        runBlocking {
            val engine = HistoryImportStack(db, preferences, Clock { 1_000 * DAY }).importHistory
            suspend fun land(workouts: List<ImportedWorkout>) =
                engine(ImportedHistory(workouts = workouts)).toList().report()
            land(List(60) { week -> benchWorkout(day = MONDAY + 14L * week, weight = KG_100) })
            val replacedStart = MONDAY + 14 * 60
            db.workoutSessionDao().insert(
                session(
                    isInProgress = false,
                    createdAt = replacedStart * DAY,
                    completedAt = (replacedStart + 7) * DAY,
                    healthConnectId = "watch",
                ),
            )
            val before = rollup()
            val nextMonday = benchWorkout(day = MONDAY + 7, weight = KG_110)

            val report = land(
                listOf(
                    benchWorkout(day = 0, weight = KG_110),
                    nextMonday.copy(startedAt = nextMonday.startedAt - 3_600_000),
                    benchWorkout(day = MONDAY + 15, weight = KG_110),
                    benchWorkout(day = replacedStart, weight = KG_110),
                ),
            )

            val kept = rollup()
            TrainingRollup.rebuild(db.openHelper.writableDatabase)
            assertEquals(4, report.workoutsImported)
            assertEquals(64, countRows("workout_session"))
            assertTrue(kept != before)
            assertEquals(rollup(), kept)
        }

    private fun rollup() =
        listOf(
            db.rowsOf("SELECT * FROM training_week ORDER BY week"),
            db.rowsOf("SELECT * FROM exercise_span ORDER BY span, exercise_id"),
        )

    private fun parsing(result: () -> ParseResult) =
        object : HistoryParser {
            override fun parse(
                source: ImportSource,
                context: ImportContext,
            ): ParseResult = result()
        }

    private suspend fun importWith(parser: HistoryParser): HistoryImportProgress =
        importHistory(
            source = { "date,exercise".byteInputStream() },
            parser = parser,
            context = ImportContext(ZoneOffset.UTC, UnitSystem.METRIC),
        ).toList().last()

    @Test
    fun `a file the parser does not recognise is refused and writes nothing`() =
        runBlocking {
            assertEquals(
                HistoryImportProgress.Failed(HistoryImportError.NotRecognised),
                importWith(parsing { ParseResult.NotRecognised }),
            )
            assertEquals(0, countRows("workout_session"))
        }

    @Test
    fun `a parser that throws on a hostile file has it refused rather than crashing`() =
        runBlocking {
            val outcome = importWith(parsing { error("unexpected column") })

            assertEquals(HistoryImportProgress.Failed(HistoryImportError.Malformed("unexpected column")), outcome)
        }

    @Test
    fun `a parsed file goes through the same engine as a parsed history`() =
        runBlocking {
            val outcome = importWith(
                parsing { ParseResult.Parsed(ImportedHistory(workouts = listOf(benchWorkout(1, KG_100)))) },
            )

            assertEquals(1, (outcome as HistoryImportProgress.Complete).report.workoutsImported)
        }

    @Test
    fun `a file with nothing in it is reported as such`() =
        runBlocking {
            assertEquals(
                HistoryImportProgress.Failed(HistoryImportError.NothingToImport),
                importWith(parsing { ParseResult.Parsed(ImportedHistory()) }),
            )
        }

    private companion object {
        const val MINUTE = 60_000L
        const val DAY = 86_400_000L

        /** The first day the rollup holds. */
        const val MONDAY = 4L
        const val NOW = 100 * DAY
        const val KG_100 = 100_000_000L
        const val KG_110 = 110_000_000L
    }
}
