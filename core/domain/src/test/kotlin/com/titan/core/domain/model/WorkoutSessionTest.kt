package com.titan.core.domain.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WorkoutSessionTest {

    private val session = WorkoutSession(lastActiveAt = 0, createdAt = 0, updatedAt = 0)

    @Test
    fun `only a figure marked as an estimate is one`() {
        assertTrue(session.copy(calories = 480, caloriesSource = CalorieSource.ESTIMATE).isCaloriesEstimate)
        assertFalse(session.copy(calories = 480, caloriesSource = CalorieSource.USER).isCaloriesEstimate)
        assertFalse(session.copy(calories = 480, caloriesSource = CalorieSource.IMPORT).isCaloriesEstimate)
    }

    @Test
    fun `a figure of unknown origin is not called an estimate`() {
        // A row from before the marker: the user may have typed it.
        assertFalse(session.copy(calories = 480, caloriesSource = null).isCaloriesEstimate)
    }

    @Test
    fun `a source with no figure is no estimate`() {
        assertFalse(session.copy(calories = null, caloriesSource = CalorieSource.ESTIMATE).isCaloriesEstimate)
    }
}
