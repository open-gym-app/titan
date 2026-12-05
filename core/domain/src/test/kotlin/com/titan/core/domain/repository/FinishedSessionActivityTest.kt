package com.titan.core.domain.repository

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.ExerciseActivity
import com.titan.core.domain.model.WorkoutActivity
import com.titan.core.domain.model.WorkoutSession
import org.junit.Assert.assertEquals
import org.junit.Test

class FinishedSessionActivityTest {

    private val finished = WorkoutSession(
        createdAt = 1_000L,
        completedAt = 2_000L,
        lastActiveAt = 2_000L,
        isInProgress = false,
        updatedAt = 2_000L,
    )

    @Test
    fun `a session logged here is what its exercises make it`() {
        val logged = FinishedSessionActivity(finished, listOf(ExerciseActivity(Discipline.STRETCHING, activity = null)))

        assertEquals(WorkoutActivity.STRETCHING, logged.activity)
    }

    @Test
    fun `an imported session is what Health Connect said it was`() {
        val imported = FinishedSessionActivity(
            session = finished.copy(healthConnectId = "run-1", healthConnectActivity = WorkoutActivity.RUNNING),
            exercises = emptyList(),
        )

        assertEquals(WorkoutActivity.RUNNING, imported.activity)
    }
}
