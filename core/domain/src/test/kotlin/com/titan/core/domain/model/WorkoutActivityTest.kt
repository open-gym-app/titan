package com.titan.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class WorkoutActivityTest {

    private fun lift(discipline: Discipline?) = ExerciseActivity(discipline, activity = null)

    private fun cardio(activity: WorkoutActivity?) = ExerciseActivity(Discipline.CARDIO, activity)

    @Test
    fun `a session of lifts is strength training`() {
        assertEquals(WorkoutActivity.STRENGTH_TRAINING, WorkoutActivity.of(listOf(lift(Discipline.STRENGTH))))
    }

    @Test
    fun `a session of only powerlifting and olympic lifts is weightlifting`() {
        val exercises = listOf(lift(Discipline.POWERLIFTING), lift(Discipline.OLYMPIC_WEIGHTLIFTING))

        assertEquals(WorkoutActivity.WEIGHTLIFTING, WorkoutActivity.of(exercises))
    }

    /** Titan suggests a warm-up for a squat session as it does for a run. */
    @Test
    fun `weightlifting with a warm-up and a cool-down stretch is still weightlifting`() {
        val exercises = listOf(
            lift(Discipline.PLYOMETRICS),
            lift(Discipline.POWERLIFTING),
            lift(Discipline.STRETCHING),
        )

        assertEquals(WorkoutActivity.WEIGHTLIFTING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `a session of only stretches is stretching`() {
        val exercises = listOf(lift(Discipline.STRETCHING), lift(Discipline.STRETCHING))

        assertEquals(WorkoutActivity.STRETCHING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `a session of only treadmill running is running`() {
        val exercises = listOf(cardio(WorkoutActivity.RUNNING), cardio(WorkoutActivity.RUNNING))

        assertEquals(WorkoutActivity.RUNNING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `a session of only stationary cycling is biking`() {
        assertEquals(WorkoutActivity.BIKING, WorkoutActivity.of(listOf(cardio(WorkoutActivity.BIKING))))
    }

    @Test
    fun `a session of cardio of several activities is other`() {
        val exercises = listOf(cardio(WorkoutActivity.RUNNING), cardio(WorkoutActivity.ROWING))

        assertEquals(WorkoutActivity.OTHER, WorkoutActivity.of(exercises))
    }

    @Test
    fun `cardio Health Connect has no type for is other, alone or beside a run`() {
        assertEquals(WorkoutActivity.OTHER, WorkoutActivity.of(listOf(cardio(null))))
        assertEquals(WorkoutActivity.OTHER, WorkoutActivity.of(listOf(cardio(WorkoutActivity.RUNNING), cardio(null))))
    }

    /** Accepting the warm-up and cool-down Titan suggests for a run appends both to it. */
    @Test
    fun `a run with a warm-up and a cool-down stretch is still a run`() {
        val exercises = listOf(
            lift(Discipline.PLYOMETRICS),
            cardio(WorkoutActivity.RUNNING),
            lift(Discipline.STRETCHING),
        )

        assertEquals(WorkoutActivity.RUNNING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `cardio of several activities is other with a warm-up too`() {
        val exercises = listOf(cardio(WorkoutActivity.RUNNING), cardio(null), lift(Discipline.STRETCHING))

        assertEquals(WorkoutActivity.OTHER, WorkoutActivity.of(exercises))
    }

    @Test
    fun `a session of only warm-up movements is strength training unless it is all stretches`() {
        val exercises = listOf(lift(Discipline.PLYOMETRICS), lift(Discipline.STRETCHING))

        assertEquals(WorkoutActivity.STRENGTH_TRAINING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `a session that mixes lifting and cardio is strength training, whatever the cardio was`() {
        val exercises = listOf(lift(Discipline.STRENGTH), cardio(WorkoutActivity.RUNNING))

        assertEquals(WorkoutActivity.STRENGTH_TRAINING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `a mixed session is strength training`() {
        val exercises = listOf(
            lift(Discipline.POWERLIFTING),
            lift(Discipline.STRETCHING),
            cardio(WorkoutActivity.ROWING),
        )

        assertEquals(WorkoutActivity.STRENGTH_TRAINING, WorkoutActivity.of(exercises))
    }

    @Test
    fun `an exercise with no discipline counts as a lift`() {
        assertEquals(
            WorkoutActivity.STRENGTH_TRAINING,
            WorkoutActivity.of(listOf(lift(Discipline.STRETCHING), lift(null))),
        )
    }

    @Test
    fun `no exercises at all is strength training`() {
        assertEquals(WorkoutActivity.STRENGTH_TRAINING, WorkoutActivity.of(emptyList()))
    }
}
