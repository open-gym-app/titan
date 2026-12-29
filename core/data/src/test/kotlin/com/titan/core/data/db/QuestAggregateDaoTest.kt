package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** The two scalar period aggregates the quest board reads. */
class QuestAggregateDaoTest : RoomTestBase() {

    private companion object {
        const val MILLIS_PER_DAY = 86_400_000L

        /** 2025-09-01, a Monday and the first of the month. */
        const val SEP_1 = 20_332L
        const val SEP_30 = SEP_1 + 29
        const val AUG_31 = SEP_1 - 1
        const val OCT_1 = SEP_1 + 30

        /** Midday on [date]. */
        fun at(epochDay: Long): Long = epochDay * MILLIS_PER_DAY + 12 * 3_600_000L

        fun kg(value: Long): Long = value * 1_000_000L
    }

    private val sessionDao by lazy { db.workoutSessionDao() }
    private val setDao by lazy { db.workoutSetDao() }

    @Test
    fun `a period with no training counts zero rather than returning nothing`() =
        runBlocking {
            assertEquals(0, sessionsIn(SEP_1, OCT_1))
        }

    @Test
    fun `every finished session in the period is counted`() =
        runBlocking {
            finishSessionOn(SEP_1)
            finishSessionOn(SEP_1 + 10)
            finishSessionOn(SEP_30)

            assertEquals(3, sessionsIn(SEP_1, OCT_1))
        }

    @Test
    fun `two sessions on one day count twice`() =
        runBlocking {
            finishSessionOn(SEP_1)
            finishSessionOn(SEP_1)

            assertEquals(2, sessionsIn(SEP_1, OCT_1))
        }

    @Test
    fun `a session imported from Health Connect does not count towards a quest`() =
        runBlocking {
            finishSessionOn(SEP_1)
            sessionDao.insert(
                session(
                    isInProgress = false,
                    lastActiveAt = at(SEP_1 + 1),
                    createdAt = at(SEP_1 + 1),
                    completedAt = at(SEP_1 + 1),
                    healthConnectId = "run-1",
                ),
            )

            assertEquals(1, sessionsIn(SEP_1, OCT_1))
        }

    @Test
    fun `a month counts its own first and last day and neither neighbour`() =
        runBlocking {
            finishSessionOn(AUG_31)
            finishSessionOn(SEP_1)
            finishSessionOn(SEP_30)
            finishSessionOn(OCT_1)

            assertEquals(2, sessionsIn(SEP_1, OCT_1))
        }

    @Test
    fun `a session still in progress is not counted`() =
        runBlocking {
            sessionDao.insert(session(isInProgress = true, lastActiveAt = at(SEP_1), createdAt = at(SEP_1)))

            assertEquals(0, sessionsIn(SEP_1, OCT_1))
        }

    @Test
    fun `a period with no lifting sums zero rather than null`() =
        runBlocking {
            assertEquals(0L, volumeIn(SEP_1, OCT_1))
        }

    @Test
    fun `volume is weight times reps over the period's completed sets`() =
        runBlocking {
            val slot = slotOn(SEP_1)
            setDao.insert(workoutSet(slot, setNumber = 1, completedAt = at(SEP_1), reps = 10, weight = kg(100)))
            setDao.insert(workoutSet(slot, setNumber = 2, completedAt = at(SEP_1), reps = 5, weight = kg(60)))

            assertEquals(kg(1_300), volumeIn(SEP_1, OCT_1))
        }

    @Test
    fun `a set that was not completed lifts nothing`() =
        runBlocking {
            val slot = slotOn(SEP_1)
            setDao.insert(
                workoutSet(
                    slot,
                    setNumber = 1,
                    isCompleted = false,
                    completedAt = at(SEP_1),
                    reps = 10,
                    weight = kg(100),
                ),
            )

            assertEquals(0L, volumeIn(SEP_1, OCT_1))
        }

    @Test
    fun `a bodyweight set with no weight on it lifts nothing rather than failing`() =
        runBlocking {
            val slot = slotOn(SEP_1)
            setDao.insert(workoutSet(slot, setNumber = 1, completedAt = at(SEP_1), reps = 20, weight = null))

            assertEquals(0L, volumeIn(SEP_1, OCT_1))
        }

    @Test
    fun `a month's volume takes its own first and last day and neither neighbour`() =
        runBlocking {
            listOf(AUG_31, SEP_1, SEP_30, OCT_1).forEach { day ->
                val slot = slotOn(day)
                setDao.insert(workoutSet(slot, setNumber = 1, completedAt = at(day), reps = 10, weight = kg(100)))
            }

            assertEquals(kg(2_000), volumeIn(SEP_1, OCT_1))
        }

    @Test
    fun `the scalar agrees with the weekly series over a range that is whole weeks`() =
        runBlocking {
            listOf(SEP_1, SEP_1 + 3, SEP_1 + 6).forEach { day ->
                val slot = slotOn(day)
                setDao.insert(workoutSet(slot, setNumber = 1, completedAt = at(day), reps = 8, weight = kg(80)))
            }

            val weekEnd = SEP_1 + 7
            val bucketed = setDao.getVolumeByWeek(SEP_1, weekEnd).first().sumOf { it.totalVolume }
            assertEquals(bucketed, volumeIn(SEP_1, weekEnd))

            val trainedByWeek = sessionDao.getTrainingByWeek(SEP_1, weekEnd).first().sumOf { it.sessionCount }
            assertEquals(trainedByWeek, sessionsIn(SEP_1, weekEnd))
        }

    private suspend fun sessionsIn(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Int = sessionDao.countFinishedIn(startEpochDay, endEpochDayExclusive).first()

    private suspend fun volumeIn(
        startEpochDay: Long,
        endEpochDayExclusive: Long,
    ): Long = setDao.getVolumeIn(startEpochDay, endEpochDayExclusive).first()

    /** A session closed out on [epochDay], the state `FinishSessionUseCase` leaves. */
    private suspend fun finishSessionOn(epochDay: Long): Long =
        sessionDao.insert(
            session(
                isInProgress = false,
                lastActiveAt = at(epochDay),
                createdAt = at(epochDay),
                completedAt = at(epochDay),
            ),
        )

    /** A session finished on [epochDay] with one exercise on it, returning the slot sets go under. */
    private suspend fun slotOn(epochDay: Long): Long {
        val exerciseId = db.exerciseDao().insert(exercise())
        val sessionId = finishSessionOn(epochDay)
        return db.sessionExerciseDao().insert(sessionExercise(sessionId, exerciseId, position = 0))
    }
}
