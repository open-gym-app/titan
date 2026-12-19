package com.titan.core.domain.integration

import com.titan.core.domain.model.SessionState
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.FakeInProgressSessionRepository
import com.titan.core.domain.stats.MuscleVolumeCalculator
import com.titan.core.domain.stats.SessionStatsCalculator
import com.titan.core.domain.stats.VolumeCalculator
import com.titan.core.domain.timer.RestTimerState
import com.titan.core.domain.timer.record
import com.titan.core.domain.timer.restTimer
import com.titan.core.domain.usecase.FakeSessionRepository
import com.titan.core.domain.usecase.FakeSessionStateRepository
import com.titan.core.domain.usecase.FinishSessionUseCase
import com.titan.core.domain.usecase.MutableClock
import com.titan.core.domain.usecase.PauseSessionUseCase
import com.titan.core.domain.usecase.ResumeSessionUseCase
import com.titan.core.domain.usecase.SessionLifecycleLock
import com.titan.core.domain.usecase.StartSessionUseCase
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/** One workout, start to finish, through the real use cases. */
class FullSessionIntegrationTest {

    private val clock = MutableClock(now = 1_700_000_000_000L)
    private val sessions = FakeSessionRepository()
    private val state = FakeSessionStateRepository()
    private val drafts = FakeInProgressSessionRepository()
    private val catalogue = Catalogue.repository()

    private val lock = SessionLifecycleLock()
    private val startSession = StartSessionUseCase(sessions, state, clock, lock)
    private val pauseSession = PauseSessionUseCase(sessions, state, clock, lock)
    private val resumeSession = ResumeSessionUseCase(sessions, state, clock, lock)
    private val finishSession = FinishSessionUseCase(sessions, state, drafts, clock, lock)

    /** The bench sets this workout logs: 8 and 8 at 80 kg, then a top single of 6 at 100 kg. */
    private val benchSets = listOf(8 to kg(80), 8 to kg(80), 6 to kg(100))

    /** The plank holds: carrying no load. */
    private val plankHolds = listOf(60L, 45L)

    /** How far into the session the pause falls: every bench set, and the rest after it. */
    private val pausedAfterMillis: Long
        get() = ((WORK_SET + REST) * benchSets.size).inWholeMilliseconds

    /**
     * Runs the workout: three bench sets with a rest after each, then two planks, with a pause and resume in the
     * middle.
     */
    private suspend fun TestScope.runWorkout(): List<WorkoutSet> {
        val timeline = Timeline(this, clock)
        val timer = restTimer()
        val restStates = record(timer)

        val started = startSession().getOrThrow()
        val bench = sessions.addExercise(started.sessionId, Catalogue.benchPress.id)
        val benchType = catalogue.exercise(Catalogue.benchPress.id).type

        val logged = mutableListOf<WorkoutSet>()
        benchSets.forEachIndexed { index, (reps, weight) ->
            timeline.advance(WORK_SET)
            logged += sessions.logValidated(
                bench,
                completedSet(completedAt = clock.now, reps = reps, weight = weight, restAfter = REST.inWholeSeconds),
                benchType,
            )

            timer.start(REST)
            assertEquals(RestTimerState.Running(REST, REST), timer.state.value)
            timeline.advance(REST)
            assertEquals("rest ${index + 1} should have run out", RestTimerState.Finished, timer.state.value)
        }

        pauseSession().getOrThrow()
        timeline.advance(BREAK)
        resumeSession().getOrThrow()

        val plank = sessions.addExercise(started.sessionId, Catalogue.plank.id)
        val plankType = catalogue.exercise(Catalogue.plank.id).type
        plankHolds.forEach { seconds ->
            timeline.advance(seconds.seconds)
            logged += sessions.logValidated(
                plank,
                completedSet(completedAt = clock.now, duration = seconds),
                plankType,
            )
        }

        assertEquals(
            "the timer should have finished once per bench set and never been cancelled",
            benchSets.size,
            restStates.states.count { it == RestTimerState.Finished },
        )
        assertEquals(logged, sessions.getSetsForSession(started.sessionId).first())
        return logged
    }

    @Test
    fun `a full workout produces the summary the stats calculator computes from its sets`() =
        runTest {
            val logged = runWorkout()
            val startedAt = (state.current as SessionState.Active).startedAt

            val summary = finishSession().getOrThrow().summary

            val stats = SessionStatsCalculator.calculate(logged, startedAt, summary.finishedAt)
            assertEquals(stats.totalSets, summary.totalSets)
            assertEquals(stats.totalVolume, summary.totalVolume)
            assertEquals(stats.exerciseBreakdown.size, summary.exerciseCount)
            assertEquals(stats.durationSeconds, summary.durationMillis / 1_000L)
        }

    @Test
    fun `the summary counts every logged set across both exercises`() =
        runTest {
            runWorkout()

            val summary = finishSession().getOrThrow().summary

            assertEquals(benchSets.size + plankHolds.size, summary.totalSets)
            assertEquals(2, summary.exerciseCount)
            assertEquals(benchSets.sumOf { (reps, weight) -> weight * reps }, summary.totalVolume)
        }

    @Test
    fun `the session lasts as long as the work, the rests and the break between them`() =
        runTest {
            val timeline = Timeline(this, clock)
            val started = startSession().getOrThrow()
            sessions.addSet(sessions.addExercise(started.sessionId, Catalogue.benchPress.id))

            timeline.advance(WORK_SET + REST + BREAK)
            val summary = finishSession().getOrThrow().summary

            assertEquals(timeline.elapsedMillis, summary.durationMillis)
        }

    @Test
    fun `the state machine walks idle active paused active finished in order`() =
        runTest {
            runWorkout()
            val started = state.current as SessionState.Active

            val finished = finishSession().getOrThrow()

            assertEquals(
                listOf(
                    SessionState.Idle,
                    started,
                    SessionState.Paused(started.sessionId, pausedAt = started.startedAt + pausedAfterMillis),
                    started,
                    finished.state,
                ),
                state.recorded,
            )
        }

    @Test
    fun `finishing closes the row out and frees the next session to start`() =
        runTest {
            runWorkout()
            val sessionId = (state.current as SessionState.Active).sessionId

            finishSession().getOrThrow()

            val closed = sessions.stored(sessionId)
            assertEquals(false, closed?.isInProgress)
            assertEquals(clock.now, closed?.completedAt)
            assertTrue("a finished session must not block the next one", startSession().isSuccess)
        }

    @Test
    fun `the session's volume attributes to the muscles its exercises trained`() =
        runTest {
            val logged = runWorkout()
            val summary = finishSession().getOrThrow().summary
            val exercises = sessions.getExercises(summary.sessionId).first()
            val links = exercises.associate { it.exerciseId to catalogue.getMuscleGroupLinks(it.exerciseId).first() }

            val byMuscle = MuscleVolumeCalculator.volumeByMuscle(logged, exercises, links)

            assertEquals(summary.totalVolume, byMuscle.getValue(Catalogue.chest))

            assertTrue(
                "these fixtures must halve exactly for the reconciliation below to hold",
                logged.all { VolumeCalculator.setVolume(it) % 2L == 0L },
            )
            assertEquals(summary.totalVolume / 2, byMuscle.getValue(Catalogue.triceps))
            assertEquals(0L, byMuscle.getValue(Catalogue.abdominals))
            assertEquals(
                listOf(Catalogue.chest, Catalogue.triceps, Catalogue.abdominals),
                byMuscle.keys.toList(),
            )
        }

    @Test
    fun `the session's top set beats everything logged before it`() =
        runTest {
            val history = listOf(
                completedSet(completedAt = 1L, reps = 5, weight = kg(90)),
                completedSet(completedAt = 2L, reps = 8, weight = kg(70)),
            )
            val logged = runWorkout()

            val heaviest = logged.mapNotNull(WorkoutSet::weight).max()
            val bestVolume = logged.maxOf(VolumeCalculator::setVolume)

            val previousHeaviest = history.mapNotNull(WorkoutSet::weight).max()
            val previousBestVolume = history.maxOf(VolumeCalculator::setVolume)
            assertEquals(kg(100), heaviest)
            assertEquals(kg(80) * 8, bestVolume)
            assertTrue("$heaviest should beat $previousHeaviest", heaviest > previousHeaviest)
            assertTrue("$bestVolume should beat $previousBestVolume", bestVolume > previousBestVolume)
        }

    @Test
    fun `a rest still running when the session is finished is the caller's to dismiss`() =
        runTest {
            val timeline = Timeline(this, clock)
            val timer = restTimer()
            val started = startSession().getOrThrow()
            sessions.addSet(sessions.addExercise(started.sessionId, Catalogue.benchPress.id))

            timer.start(REST)
            timeline.advance(REST / 2)
            finishSession().getOrThrow()

            assertEquals(RestTimerState.Running(REST / 2, REST), timer.state.value)
            timer.cancel()
            assertEquals(RestTimerState.Idle, timer.state.value)
        }

    private companion object {
        /** How long a working set takes to perform. */
        val WORK_SET = 45.seconds

        /** The rest between two sets, the app's default before the user changes it. */
        val REST = UserPreferences.DEFAULT_REST_DURATION

        /** The break between the two exercises, taken with the session paused. */
        val BREAK = 5.minutes
    }
}
