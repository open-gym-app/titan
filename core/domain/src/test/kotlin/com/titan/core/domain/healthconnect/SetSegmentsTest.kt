package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSet
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SetSegmentsTest {

    private fun performed(
        id: Long,
        completedAt: Long,
        duration: Long? = null,
        exercise: Long = 1L,
        setNumber: Int = id.toInt(),
        reps: Int? = 8,
        weight: Long? = 60_000_000L,
        rpe: Int? = 85,
        completed: Boolean = true,
        name: String = "Barbell Squat",
        discipline: Discipline? = Discipline.STRENGTH,
        activity: WorkoutActivity? = null,
    ) = PerformedSet(
        set = WorkoutSet(
            id = id,
            sessionExerciseId = exercise,
            setNumber = setNumber,
            reps = reps,
            weight = weight,
            duration = duration,
            rpe = rpe,
            completedAt = completedAt,
            isCompleted = completed,
            createdAt = 0L,
            updatedAt = 0L,
        ),
        sessionExerciseId = exercise,
        exerciseName = name,
        discipline = discipline,
        activity = activity,
    )

    private fun spans(
        vararg sets: PerformedSet,
        start: Long = 0L,
        end: Long = 600_000L,
    ) = SetSegments.of(sets.toList(), start, end).map { it.startedAt to it.endedAt }

    @Test
    fun `a counted set is the second before its tick and a timed one reaches back its duration`() {
        assertEquals(
            listOf(99_000L to 100_000L, 140_000L to 200_000L),
            spans(performed(1, 100_000L), performed(2, 200_000L, duration = 60L)),
        )
    }

    @Test
    fun `sets ticked in a hurry are laid end to end`() {
        assertEquals(
            listOf(97_300L to 98_300L, 98_300L to 99_300L, 99_300L to 100_300L),
            spans(performed(1, 100_000L), performed(2, 100_000L), performed(3, 100_300L)),
        )
    }

    @Test
    fun `no set is squeezed out at the start of the session, and none leaves it`() {
        val spans = spans(
            performed(1, -5_000L),
            performed(2, 0L),
            performed(3, 0L),
            performed(4, 900_000L, duration = 10_000L),
            end = 600_000L,
        )

        assertEquals(4, spans.size)
        spans.forEach { (start, end) -> assertTrue(start >= 0L && end <= 600_000L && end > start) }
        spans.zipWithNext().forEach { (earlier, later) -> assertTrue(earlier.second <= later.first) }
    }

    @Test
    fun `a session shorter than its sets loses the earliest`() {
        assertEquals(
            listOf(0L to 1L, 1L to 2L),
            spans(performed(1, 5L), performed(2, 5L), performed(3, 5L), end = 2L),
        )
    }

    @Test
    fun `set indexes count within each exercise of a superset, skipping sets not done`() {
        val segments = SetSegments.of(
            listOf(
                performed(1, 10_000L, exercise = 1L, setNumber = 1),
                performed(2, 20_000L, exercise = 2L, setNumber = 1),
                performed(3, 30_000L, exercise = 1L, setNumber = 3),
                performed(4, 40_000L, exercise = 1L, setNumber = 2, completed = false),
                performed(5, 50_000L, exercise = 2L, setNumber = 2),
            ),
            sessionStartedAt = 0L,
            sessionEndedAt = 60_000L,
        )

        assertEquals(listOf(0, 0, 1, 1), segments.map { it.setIndex })
    }

    @Test
    fun `figures are carried in their stored units and dropped where Health Connect would refuse them`() {
        val (kept, dropped) = SetSegments.of(
            listOf(
                performed(1, 10_000L),
                performed(2, 20_000L, reps = null, weight = 2_000_000_000L, rpe = null),
            ),
            sessionStartedAt = 0L,
            sessionEndedAt = 60_000L,
        )

        assertEquals(Triple(8, 60_000_000L, 85), Triple(kept.repetitions, kept.weight, kept.rpe))
        assertEquals(0, dropped.repetitions)
        assertNull(dropped.weight)
        assertNull(dropped.rpe)
    }

    @Test
    fun `an exercise's segment type is told from its activity, discipline or name`() {
        val expected = mapOf(
            "Barbell Bench Press - Medium Grip" to HealthConnectSegmentType.BENCH_PRESS,
            "Lying Leg Curls" to HealthConnectSegmentType.LEG_CURL,
            "Hammer Curls" to HealthConnectSegmentType.ARM_CURL,
            "Palms-Up Barbell Wrist Curl Over A Bench" to HealthConnectSegmentType.OTHER_WORKOUT,
            "Romanian Deadlift" to HealthConnectSegmentType.DEADLIFT,
            "Wide-Grip Lat Pulldown" to HealthConnectSegmentType.LAT_PULL_DOWN,
            "Pullups" to HealthConnectSegmentType.PULL_UP,
            "Side Lateral Raise" to HealthConnectSegmentType.LATERAL_RAISE,
            "My own thing" to HealthConnectSegmentType.OTHER_WORKOUT,
            // Another movement named inside each: none is the type its name contains.
            "Standing Dumbbell Upright Row" to HealthConnectSegmentType.OTHER_WORKOUT,
            "Dumbbell Lying Rear Lateral Raise" to HealthConnectSegmentType.OTHER_WORKOUT,
            "Calf Press On The Leg Press Machine" to HealthConnectSegmentType.OTHER_WORKOUT,
            "Kettlebell Turkish Get-Up (Lunge style)" to HealthConnectSegmentType.OTHER_WORKOUT,
            "Step-up with Knee Raise" to HealthConnectSegmentType.OTHER_WORKOUT,
            "Squat Jerk" to HealthConnectSegmentType.OTHER_WORKOUT,
        )

        expected.forEach { (name, type) ->
            assertEquals(name, type, HealthConnectSegmentType.of(performed(1, 0L, name = name)))
        }
        assertEquals(
            HealthConnectSegmentType.STRETCHING,
            HealthConnectSegmentType.of(performed(1, 0L, discipline = Discipline.STRETCHING)),
        )
        assertEquals(
            HealthConnectSegmentType.BIKING_STATIONARY,
            HealthConnectSegmentType.of(
                performed(1, 0L, name = "Recumbent Bike", activity = WorkoutActivity.BIKING),
            ),
        )
        assertEquals(
            HealthConnectSegmentType.RUNNING_TREADMILL,
            HealthConnectSegmentType.of(
                performed(1, 0L, name = "Running, Treadmill", activity = WorkoutActivity.RUNNING),
            ),
        )
    }
}
