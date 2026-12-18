package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.integration.FakeExerciseRepository
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.FinishedSessionActivity
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

/**
 * The growth, the backfill and the lean, over one training log: what each reads of the history
 * and what it stores.
 */
class PetEvolutionUseCasesTest {

    private val sessions = FakeSessionRepository()
    private val exercises = FakeExerciseRepository(
        listOf(
            Exercise(id = SQUAT, name = "Squat", type = ExerciseType.STRENGTH),
            Exercise(id = ROW, name = "Row", type = ExerciseType.ENDURANCE),
            Exercise(id = PLANK, name = "Plank", type = ExerciseType.ISOMETRIC),
        ),
    )
    private val healthConnect = FakeHealthConnectSessionRepository()
    private val pets = FakePetRepository()
    private val gamification = FakeGamificationRepository()
    private val history = ReadTrainingHistoryUseCase(sessions, exercises, healthConnect)
    private val decide = DecidePetEvolutionUseCase(history)
    private val grow = GrowPetUseCase(pets, gamification, history, decide)
    private var now = 0L
    private val settle = SettlePetEvolutionUseCase(pets, history, decide) { now }

    // ─── The history ────────────────────────────────────────────────────────────────────

    @Test
    fun `the history is the sessions finished in the span, with their length, kind and pay`() =
        runTest {
            log(day = 1, minutes = 30, WorkoutActivity.RUNNING, ROW to 2)
            val inside = log(day = 3, minutes = 45, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 4)
            log(day = 5, minutes = 20, WorkoutActivity.YOGA, PLANK to 1)

            val read = history(from = days(2), until = days(4))

            assertEquals(listOf(inside), read.map { it.sessionId })
            assertEquals(45, read.single().minutes)
            assertEquals(WorkoutActivity.STRENGTH_TRAINING, read.single().activity)
            assertEquals(4, read.single().paidSets.strength)
            assertEquals(listOf(days(3)), history.finishedAt(from = days(2), until = days(4)))
        }

    // ─── The growth ─────────────────────────────────────────────────────────────────────

    @Test
    fun `the growth that takes a pet to the adult stage stores the branch its last six weeks picked`() =
        runTest {
            pets.put(pet(xp = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel) - 1, hatchedDay = 0))
            // A month and a half before the crossing, outside the window: it does not count.
            log(day = 1, minutes = 120, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 9)
            listOf(20L, 30L, 40L).forEach { log(day = it, minutes = 60, WorkoutActivity.ROWING, ROW to 3) }
            val crossing = log(day = 50, minutes = 30, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 3)

            val growth = grow(crossing)!!

            assertEquals(PetStage.ADULT, growth.stageAfter)
            assertEquals(PetBranch.ENGINE, pets.held.single().branch)

            // Lifting every day from now on changes nothing: the branch is the pet's.
            val later = log(day = 51, minutes = 120, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 20)
            grow(later)
            assertEquals(PetBranch.ENGINE, pets.held.single().branch)
        }

    @Test
    fun `the growth that takes a pet to the titan stage marks it steadfast, or not`() =
        runTest {
            val titanAt = XpCalculator.xpRequiredForLevel(PetStage.TITAN.fromLevel)
            pets.put(pet(xp = titanAt - 1, hatchedDay = 0, branch = PetBranch.FLOW))
            (0L until 4L).forEach { week -> log(day = week * 7 + 1, minutes = 30, WorkoutActivity.YOGA, PLANK to 3) }
            val crossing = log(day = 4 * 7 + 1, minutes = 30, WorkoutActivity.YOGA, PLANK to 3)

            grow(crossing)

            assertTrue(pets.held.single().steadfast)
            assertEquals(PetBranch.FLOW, pets.held.single().branch)
        }

    @Test
    fun `a pet that trained in one week of five is not steadfast`() =
        runTest {
            pets.put(
                pet(
                    xp = XpCalculator.xpRequiredForLevel(PetStage.TITAN.fromLevel) - 1,
                    hatchedDay = 0,
                    branch = PetBranch.POWER,
                ),
            )
            val crossing = log(day = 4 * 7 + 1, minutes = 30, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 3)

            grow(crossing)

            assertFalse(pets.held.single().steadfast)
        }

    @Test
    fun `a titan not settled yet takes its branch and its steadfast mark from the next growth`() =
        runTest {
            pets.put(pet(xp = XpCalculator.xpRequiredForLevel(PetStage.TITAN.fromLevel) + 10, hatchedDay = 0))
            (0L until 4L).forEach { week -> log(day = week * 7 + 1, minutes = 30, WorkoutActivity.YOGA, PLANK to 3) }
            val next = log(day = 4 * 7 + 1, minutes = 30, WorkoutActivity.YOGA, PLANK to 3)

            grow(next)

            assertEquals(PetBranch.FLOW, pets.held.single().branch)
            assertTrue(pets.held.single().steadfast)
            now = days(30)
            assertEquals(0, settle())
        }

    @Test
    fun `a growth inside a stage decides nothing`() =
        runTest {
            pets.put(pet(xp = 0, hatchedDay = 0))
            val session = log(day = 1, minutes = 30, WorkoutActivity.RUNNING, ROW to 3)

            assertEquals(PetStage.HATCHLING, grow(session)!!.stageAfter)

            assertNull(pets.held.single().branch)
        }

    // ─── The backfill ───────────────────────────────────────────────────────────────────

    @Test
    fun `a pet grown before branches existed is settled from the window before it reached the stage`() =
        runTest {
            pets.put(pet(xp = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel) + 10, hatchedDay = 0))
            // Enough paid lifting to replay the pet to the adult stage, the last of it at day 60…
            val toAdult = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel)
            val perSession = 150L
            val count = ((toAdult + perSession - 1) / perSession).toInt()
            (0 until count).forEach { i ->
                log(
                    day = 60L - (count - 1 - i) / 2,
                    minutes = 30,
                    WorkoutActivity.STRENGTH_TRAINING,
                    SQUAT to 20,
                )
            }
            // …then weeks of running after it, more minutes than all that lifting: not what it
            // trained for the stage, and what a read of the latest six weeks would pick.
            (0 until 20).forEach { log(day = 70L + it, minutes = 120, WorkoutActivity.RUNNING, ROW to 3) }
            now = days(90)

            assertEquals(1, settle())

            assertEquals(PetBranch.POWER, pets.held.single().branch)
            assertFalse(pets.held.single().steadfast)
            assertEquals(0, settle())
        }

    @Test
    fun `a replay that never reaches the stage reads the window before the latest session`() =
        runTest {
            pets.put(pet(xp = XpCalculator.xpRequiredForLevel(PetStage.TITAN.fromLevel), hatchedDay = 0))
            log(day = 1, minutes = 120, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 3)
            (0L until 3L).forEach { log(day = 40 + it, minutes = 60, WorkoutActivity.YOGA, PLANK to 3) }
            now = days(45)

            settle()

            assertEquals(PetBranch.FLOW, pets.held.single().branch)
        }

    @Test
    fun `a pet with no history at all settles on power, now`() =
        runTest {
            pets.put(pet(xp = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel), hatchedDay = 0))
            now = days(3)

            assertEquals(1, settle())

            assertEquals(PetBranch.POWER, pets.held.single().branch)
        }

    @Test
    fun `a pet below the adult stage, or already branched, is left alone`() =
        runTest {
            pets.put(pet(xp = 0, hatchedDay = 0))
            pets.put(
                pet(
                    xp = XpCalculator.xpRequiredForLevel(PetStage.ADULT.fromLevel),
                    hatchedDay = 0,
                    branch = PetBranch.FLOW,
                ).copy(id = 2),
            )

            assertEquals(0, settle())

            assertEquals(listOf(null, PetBranch.FLOW), pets.held.sortedBy { it.id }.map { it.branch })
        }

    // ─── The lean ───────────────────────────────────────────────────────────────────────

    @Test
    fun `the lean is the scores of the same six weeks the branch will read`() =
        runTest {
            val pet = pet(xp = 0, hatchedDay = 0)
            log(day = 1, minutes = 100, WorkoutActivity.RUNNING, ROW to 3)
            log(day = 50, minutes = 40, WorkoutActivity.STRENGTH_TRAINING, SQUAT to 3)
            log(day = 51, minutes = 20, WorkoutActivity.STRETCHING, PLANK to 3)

            val lean = decide.lean(pet, at = days(52))

            assertEquals(40.0, lean.scores.power, 0.0)
            assertEquals(0.0, lean.scores.engine, 0.0)
            assertEquals(30.0, lean.scores.flow, 0.0)
            assertEquals(PetBranch.POWER, lean.toward)
        }

    /** A session that ran [minutes] and finished on [day], of [activity], with [sets] paid sets per exercise. */
    private suspend fun log(
        day: Long,
        minutes: Int,
        activity: WorkoutActivity,
        vararg sets: Pair<Long, Int>,
    ): Long {
        val end = days(day)
        val start = end - minutes * MINUTE
        val session = WorkoutSession(
            completedAt = end,
            isInProgress = false,
            lastActiveAt = end,
            createdAt = start,
            updatedAt = end,
        )
        val id = sessions.insert(session)
        sets.forEach { (exerciseId, count) ->
            val slot = sessions.addExercise(sessionId = id, exerciseId = exerciseId)
            repeat(count) { sessions.addSet(slot, reps = 5) }
        }
        healthConnect.sessions += FinishedSessionActivity(
            session.copy(id = id, healthConnectActivity = activity),
            emptyList(),
        )
        return id
    }

    private fun pet(
        xp: Long,
        hatchedDay: Long,
        branch: PetBranch? = null,
    ) = Pet(
        id = 1,
        speciesId = "kettle_ram",
        hatchedAt = Instant.ofEpochMilli(days(hatchedDay)),
        xp = xp,
        stats = PetStats.ZERO,
        nickname = null,
        isActive = true,
        branch = branch,
    )

    private fun days(day: Long) = day * DAY

    private companion object {
        const val SQUAT = 10L
        const val ROW = 11L
        const val PLANK = 12L
        const val DAY = 86_400_000L
        const val MINUTE = 60_000L
    }
}
