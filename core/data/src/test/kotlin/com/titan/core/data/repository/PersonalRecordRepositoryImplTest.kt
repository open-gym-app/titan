package com.titan.core.data.repository

import app.cash.turbine.test
import com.titan.core.data.db.RoomTestBase
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.exercise
import com.titan.core.data.db.session
import com.titan.core.data.db.sessionExercise
import com.titan.core.data.db.tag
import com.titan.core.data.db.workoutSet
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.domain.fake.aRecord
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/** [PersonalRecordRepositoryImpl] against a real (Robolectric) SQLite. */
class PersonalRecordRepositoryImplTest : RoomTestBase() {

    private val repository by lazy {
        PersonalRecordRepositoryImpl(
            personalRecordDao = db.personalRecordDao(),
            personalRecordMapper = PersonalRecordMapper(),
        )
    }

    /** A set to hang records off. */
    private suspend fun seedSet(exerciseName: String): Pair<Long, Long> {
        val exerciseId = db.exerciseDao().insert(exercise(name = exerciseName))
        val sessionId = db.workoutSessionDao().insert(session())
        val sessionExerciseId = db.sessionExerciseDao().insert(
            sessionExercise(sessionId = sessionId, exerciseId = exerciseId, position = 0),
        )
        val setId = db.workoutSetDao().insert(workoutSet(sessionExerciseId = sessionExerciseId, setNumber = 1))
        return exerciseId to setId
    }

    private suspend fun record(
        exerciseId: Long,
        setId: Long,
        type: PrType,
        achievedAt: Long,
        weight: Long? = null,
        reps: Int? = null,
        distance: Long? = null,
        duration: Long? = null,
    ) = db.personalRecordDao().insert(
        PersonalRecordEntity(
            exerciseId = exerciseId,
            workoutSetId = setId,
            prType = type.name,
            weight = weight,
            reps = reps,
            distance = distance,
            duration = duration,
            achievedAt = achievedAt,
        ),
    )

    /** Tags [exerciseId] with the system tag [name], creating the tag row if it is not there. */
    private suspend fun tagExercise(
        exerciseId: Long,
        name: String,
    ) {
        val tagId = db.tagDao().insert(tag(name = name, isSystem = true))
        db.exerciseDao().addTag(ExerciseTagEntity(exerciseId = exerciseId, tagId = tagId))
    }

    /** Asserts that [change] makes the record count emit again. */
    private suspend fun assertRecordCountEmitsAfter(change: suspend () -> Unit) =
        repository.observeRecordCount().test(timeout = 5.seconds) {
            awaitItem()
            change()
            awaitItem()
            cancelAndIgnoreRemainingEvents()
        }

    @Test
    fun `the record count emits again when another session becomes the last finished`() =
        runBlocking {
            assertRecordCountEmitsAfter {
                db.workoutSessionDao().insert(session(isInProgress = false, createdAt = 5_000, completedAt = 6_000))
            }
        }

    @Test
    fun `the record count emits again when an exercise is renamed`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 1_000, reps = 5)

            assertRecordCountEmitsAfter {
                db.exerciseDao().update(exercise(name = "Flat Bench Press").copy(id = exerciseId))
            }
        }

    @Test
    fun `the record count stays silent when an exercise changes but keeps its name`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 1_000, reps = 5)

            repository.observeRecordCount().test(timeout = 5.seconds) {
                awaitItem()
                db.exerciseDao().update(exercise(name = "Bench Press").copy(id = exerciseId, notes = "Pause"))
                delay(500)
                expectNoEvents()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `the record count emits again when an exercise is tagged with a pace style`() =
        runBlocking {
            val (exerciseId, _) = seedSet("Rowing")

            assertRecordCountEmitsAfter { tagExercise(exerciseId, PaceStyle.TAG_NAMES.first()) }
        }

    @Test
    fun `an empty table yields no records`() =
        runBlocking {
            assertTrue(repository.getHeadlineRecords().first().isEmpty())
        }

    @Test
    fun `the heaviest lift outranks every other kind of record`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 200, reps = 12)
            record(exerciseId, setId, PrType.MAX_WEIGHT, achievedAt = 100, weight = 92_000_000)
            record(exerciseId, setId, PrType.ESTIMATED_1RM, achievedAt = 300, weight = 104_000_000)

            val headline = repository.getHeadlineRecords().first().getValue(exerciseId)

            assertEquals(PrType.MAX_WEIGHT, headline.type)
            assertEquals(92_000_000L, headline.weight)
        }

    @Test
    fun `an exercise with only rep records shows the most recent of them`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Pull-Up")
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 100, reps = 12)
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 500, reps = 14)

            val headline = repository.getHeadlineRecords().first().getValue(exerciseId)

            assertEquals(PrType.MAX_REPS, headline.type)
            assertEquals(14, headline.reps)
        }

    @Test
    fun `two records of a kind at the same instant are headlined by the one added last`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Pull-Up")
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 500, reps = 12)
            record(exerciseId, setId, PrType.MAX_REPS, achievedAt = 500, reps = 14)

            assertEquals(14, repository.getHeadlineRecords().first().getValue(exerciseId).reps)
        }

    @Test
    fun `a run is headlined by its distance and a hold by its time`() =
        runBlocking {
            val (run, runSet) = seedSet("Running, Outdoor")
            val (plank, plankSet) = seedSet("Plank")
            record(run, runSet, PrType.BEST_PACE, achievedAt = 300, distance = 500_000, duration = 1_634)
            record(run, runSet, PrType.MAX_DURATION, achievedAt = 300, duration = 1_634)
            record(run, runSet, PrType.MAX_DISTANCE, achievedAt = 100, distance = 500_000)
            record(
                plank,
                plankSet,
                PrType.MAX_WEIGHTED_HOLD,
                achievedAt = 300,
                weight = 20_000_000L * 60,
                duration = 60,
            )
            record(plank, plankSet, PrType.MAX_DURATION, achievedAt = 100, duration = 150)

            val headlines = repository.getHeadlineRecords().first()

            assertEquals(PrType.MAX_DISTANCE, headlines.getValue(run).type)
            assertEquals(PrType.MAX_DURATION, headlines.getValue(plank).type)
        }

    @Test
    fun `a record reads its pace in the style its exercise is tagged with`() =
        runBlocking {
            val (ride, rideSet) = seedSet("Bicycling")
            val (swim, swimSet) = seedSet("Swimming, Freestyle")
            val (run, runSet) = seedSet("Running, Outdoor")
            tagExercise(ride, PaceStyle.SPEED_TAG)
            tagExercise(swim, PaceStyle.SWIM_TAG)
            listOf(ride to rideSet, swim to swimSet, run to runSet).forEach { (exercise, set) ->
                record(exercise, set, PrType.BEST_PACE, achievedAt = 100, distance = 100_000, duration = 300)
            }

            val headlines = repository.getHeadlineRecords().first()
            assertEquals(PaceStyle.SPEED, headlines.getValue(ride).paceStyle)
            assertEquals(PaceStyle.SWIM_PACE, headlines.getValue(swim).paceStyle)
            assertEquals(PaceStyle.PACE, headlines.getValue(run).paceStyle)

            assertEquals(PaceStyle.SPEED, repository.getRecordsForExercise(ride).first().single().paceStyle)
            val page = repository.getRecordsPage(type = PrType.BEST_PACE, offset = 0, limit = 10)
            assertEquals(
                mapOf(ride to PaceStyle.SPEED, swim to PaceStyle.SWIM_PACE, run to PaceStyle.PACE),
                page.associate { it.record.exerciseId to it.record.paceStyle },
            )
        }

    @Test
    fun `each exercise gets its own headline`() =
        runBlocking {
            val (bench, benchSet) = seedSet("Bench Press")
            val (pullUp, pullUpSet) = seedSet("Pull-Up")
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 92_000_000)
            record(pullUp, pullUpSet, PrType.MAX_REPS, achievedAt = 100, reps = 14)

            val headlines = repository.getHeadlineRecords().first()

            assertEquals(setOf(bench, pullUp), headlines.keys)
            assertEquals(PrType.MAX_WEIGHT, headlines.getValue(bench).type)
            assertEquals(PrType.MAX_REPS, headlines.getValue(pullUp).type)
        }

    @Test
    fun `a record whose type this build cannot read is dropped rather than guessed at`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            db.personalRecordDao().insert(
                PersonalRecordEntity(
                    exerciseId = exerciseId,
                    workoutSetId = setId,
                    prType = "MAX_AURA",
                    weight = 92_000_000,
                    achievedAt = 100,
                ),
            )

            assertTrue(repository.getHeadlineRecords().first().isEmpty())
        }

    @Test
    fun `one exercise's records come back newest first, and another exercise's are not among them`() =
        runBlocking {
            val (bench, benchSet) = seedSet("Bench Press")
            val (squat, squatSet) = seedSet("Back Squat")
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 80_000_000)
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 300, weight = 85_000_000)
            record(bench, benchSet, PrType.MAX_REPS, achievedAt = 200, reps = 12)
            record(squat, squatSet, PrType.MAX_WEIGHT, achievedAt = 400, weight = 140_000_000)

            val records = repository.getRecordsForExercise(bench).first()

            assertEquals(listOf(300L, 200L, 100L), records.map(PersonalRecord::achievedAt))
            assertEquals(85_000_000L, records.first { it.type == PrType.MAX_WEIGHT }.weight)
        }

    @Test
    fun `a record whose type this build cannot read is dropped from the exercise's list`() =
        runBlocking {
            val (bench, benchSet) = seedSet("Bench Press")
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 80_000_000)
            db.personalRecordDao().insert(
                PersonalRecordEntity(
                    exerciseId = bench,
                    workoutSetId = benchSet,
                    prType = "MAX_WATTS",
                    achievedAt = 200,
                ),
            )

            val records = repository.getRecordsForExercise(bench).first()

            assertEquals(listOf(PrType.MAX_WEIGHT), records.map(PersonalRecord::type))
        }

    @Test
    fun `an exercise with no records reads as an empty list`() =
        runBlocking {
            val (bench, _) = seedSet("Bench Press")

            assertTrue(repository.getRecordsForExercise(bench).first().isEmpty())
        }

    /** One set of [exerciseId] performed at [position] in [sessionId], for records to hang off. */
    private suspend fun setIn(
        sessionId: Long,
        exerciseId: Long,
        position: Int,
    ): Long {
        val sessionExerciseId = db.sessionExerciseDao().insert(
            sessionExercise(sessionId = sessionId, exerciseId = exerciseId, position = position),
        )
        return db.workoutSetDao().insert(workoutSet(sessionExerciseId = sessionExerciseId, setNumber = 1))
    }

    @Test
    fun `a faster row over the same distance is this session's record although the headline is not`() =
        runBlocking {
            val rowing = db.exerciseDao().insert(exercise(name = "Rowing, Stationary"))
            val first = db.workoutSessionDao().insert(session())
            val second = db.workoutSessionDao().insert(session())
            val firstSet = setIn(first, rowing, position = 0)
            val secondSet = setIn(second, rowing, position = 0)
            record(rowing, firstSet, PrType.MAX_DISTANCE, achievedAt = 100, distance = 500_000)
            record(rowing, firstSet, PrType.BEST_PACE, achievedAt = 100, distance = 500_000, duration = 390)
            record(rowing, firstSet, PrType.MAX_DURATION, achievedAt = 100, duration = 390)
            record(rowing, secondSet, PrType.BEST_PACE, achievedAt = 200, distance = 500_000, duration = 375)

            assertEquals(firstSet, repository.getHeadlineRecords().first().getValue(rowing).workoutSetId)
            val setHere = repository.getRecordsForSession(second).first()
            assertEquals(listOf(PrType.BEST_PACE), setHere.map(PersonalRecord::type))
            assertEquals(375L, setHere.single().duration)
            assertEquals(setOf(first, second), repository.observeSessionsWithRecords(listOf(first, second)).first())
        }

    @Test
    fun `a session's records come in the order it performed its exercises, each led by its headline kind`() =
        runBlocking {
            val bench = db.exerciseDao().insert(exercise(name = "Bench Press"))
            val rowing = db.exerciseDao().insert(exercise(name = "Rowing, Stationary"))
            val sessionId = db.workoutSessionDao().insert(session())
            val rowingSet = setIn(sessionId, rowing, position = 0)
            val benchSet = setIn(sessionId, bench, position = 1)
            record(bench, benchSet, PrType.MAX_VOLUME, achievedAt = 300, weight = 1_000_000_000)
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 300, weight = 100_000_000)
            record(rowing, rowingSet, PrType.MAX_DURATION, achievedAt = 100, duration = 390)
            record(rowing, rowingSet, PrType.MAX_DISTANCE, achievedAt = 100, distance = 500_000)

            val records = repository.getRecordsForSession(sessionId).first()

            assertEquals(
                listOf(PrType.MAX_DISTANCE, PrType.MAX_DURATION, PrType.MAX_WEIGHT, PrType.MAX_VOLUME),
                records.map(PersonalRecord::type),
            )
        }

    @Test
    fun `a session that set nothing has no records and no badge`() =
        runBlocking {
            val (bench, benchSet) = seedSet("Bench Press")
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 80_000_000)
            val idle = db.workoutSessionDao().insert(session())
            setIn(idle, bench, position = 0)

            assertTrue(repository.getRecordsForSession(idle).first().isEmpty())
            assertTrue(idle !in repository.observeSessionsWithRecords(listOf(idle)).first())
        }

    @Test
    fun `count is every row, across exercises and types`() =
        runBlocking {
            val (bench, benchSet) = seedSet("Bench Press")
            val (pullUp, pullUpSet) = seedSet("Pull-Up")
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 92_000_000)
            record(bench, benchSet, PrType.MAX_REPS, achievedAt = 100, reps = 8)
            record(pullUp, pullUpSet, PrType.MAX_REPS, achievedAt = 100, reps = 14)

            assertEquals(3, repository.count(Int.MAX_VALUE))
        }

    @Test
    fun `count includes a row this build's mapper cannot read`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            db.personalRecordDao().insert(
                PersonalRecordEntity(
                    exerciseId = exerciseId,
                    workoutSetId = setId,
                    prType = "MAX_AURA",
                    weight = 92_000_000,
                    achievedAt = 100,
                ),
            )

            assertEquals(1, repository.count(Int.MAX_VALUE))
        }

    @Test
    fun `count is zero on an empty table`() =
        runBlocking {
            assertEquals(0, repository.count(Int.MAX_VALUE))
        }

    @Test
    fun `insertIfBetter writes a row through the mapper when nothing is on file yet`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")

            val written = repository.insertIfBetter(
                exerciseId = exerciseId,
                type = PrType.MAX_WEIGHT,
                record = aRecord(
                    exerciseId = exerciseId,
                    workoutSetId = setId,
                    type = PrType.MAX_WEIGHT,
                    weight = 92_000_000,
                    achievedAt = 100,
                ),
            ) { current -> current == null }

            assertEquals(92_000_000L, written?.weight)
            assertEquals(1, db.personalRecordDao().getByExercise(exerciseId).first().size)
        }

    @Test
    fun `insertIfBetter writes nothing and returns null when isBetter rejects the current row`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            record(exerciseId, setId, PrType.MAX_WEIGHT, achievedAt = 100, weight = 95_000_000)

            val written = repository.insertIfBetter(
                exerciseId = exerciseId,
                type = PrType.MAX_WEIGHT,
                record = aRecord(
                    exerciseId = exerciseId,
                    workoutSetId = setId,
                    type = PrType.MAX_WEIGHT,
                    weight = 92_000_000,
                    achievedAt = 200,
                ),
            ) { current -> (current?.weight ?: 0L) < 92_000_000L }

            assertNull(written)
            assertEquals(1, db.personalRecordDao().getByExercise(exerciseId).first().size)
        }

    @Test
    fun `insertIfBetter hands isBetter the best row of that type, not the most recent`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            record(exerciseId, setId, PrType.MAX_WEIGHT, achievedAt = 100, weight = 95_000_000)
            record(exerciseId, setId, PrType.MAX_WEIGHT, achievedAt = 200, weight = 92_000_000)

            var seenCurrent: PersonalRecord? = null
            repository.insertIfBetter(
                exerciseId = exerciseId,
                type = PrType.MAX_WEIGHT,
                record = aRecord(
                    exerciseId = exerciseId,
                    workoutSetId = setId,
                    type = PrType.MAX_WEIGHT,
                    weight = 96_000_000,
                    achievedAt = 300,
                ),
            ) { current ->
                seenCurrent = current
                true
            }

            assertEquals(95_000_000L, seenCurrent?.weight)
        }

    @Test
    fun `the best pace on file is the fastest, and one with no figure is last`() =
        runBlocking {
            val (run, set) = seedSet("Running, Outdoor")
            record(run, set, PrType.BEST_PACE, achievedAt = 100, distance = 500_000, duration = 1_500)
            record(run, set, PrType.BEST_PACE, achievedAt = 200, distance = 500_000, duration = 1_600)
            record(run, set, PrType.BEST_PACE, achievedAt = 300)

            assertEquals(1_500L, repository.getHeadlineRecords().first().getValue(run).duration)
            assertEquals(1_500L, db.personalRecordDao().getBestByTypeOnce(run, "BEST_PACE")?.duration)
        }

    @Test
    fun `the headline is the best of its kind, not the most recent`() =
        runBlocking {
            val (exerciseId, setId) = seedSet("Bench Press")
            record(exerciseId, setId, PrType.MAX_WEIGHT, achievedAt = 100, weight = 110_000_000)
            record(exerciseId, setId, PrType.MAX_WEIGHT, achievedAt = 200, weight = 100_000_000)

            assertEquals(110_000_000L, repository.getHeadlineRecords().first().getValue(exerciseId).weight)
        }

    @Test
    fun `insertIfBetter does not cross exercises or types`() =
        runBlocking {
            val (bench, benchSet) = seedSet("Bench Press")
            val (pullUp, pullUpSet) = seedSet("Pull-Up")
            record(bench, benchSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 92_000_000)
            record(pullUp, pullUpSet, PrType.MAX_WEIGHT, achievedAt = 100, weight = 1_000_000)

            var seenForBenchReps: PersonalRecord? = null
            repository.insertIfBetter(
                exerciseId = bench,
                type = PrType.MAX_REPS,
                record = aRecord(
                    exerciseId = bench,
                    workoutSetId = benchSet,
                    type = PrType.MAX_REPS,
                    reps = 12,
                    achievedAt = 200,
                ),
            ) { current ->
                seenForBenchReps = current
                true
            }
            assertNull(seenForBenchReps)

            var seenForPullUpWeight: PersonalRecord? = null
            repository.insertIfBetter(
                exerciseId = pullUp,
                type = PrType.MAX_WEIGHT,
                record = aRecord(
                    exerciseId = pullUp,
                    workoutSetId = pullUpSet,
                    type = PrType.MAX_WEIGHT,
                    weight = 2_000_000,
                    achievedAt = 200,
                ),
            ) { current ->
                seenForPullUpWeight = current
                true
            }
            assertEquals(1_000_000L, seenForPullUpWeight?.weight)
        }
}
