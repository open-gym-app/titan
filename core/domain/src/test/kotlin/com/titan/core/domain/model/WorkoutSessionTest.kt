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

    @Test
    fun `only a figure marked as read from Health Connect is said to come from there`() {
        assertTrue(
            session.copy(calories = 512, caloriesSource = CalorieSource.HEALTH_CONNECT).isCaloriesFromHealthConnect,
        )
        assertFalse(session.copy(calories = 512, caloriesSource = CalorieSource.ESTIMATE).isCaloriesFromHealthConnect)
        assertFalse(
            session.copy(calories = null, caloriesSource = CalorieSource.HEALTH_CONNECT).isCaloriesFromHealthConnect,
        )
    }

    @Test
    fun `a measurement replaces a guess, an earlier measurement and no figure`() {
        assertTrue(session.copy(calories = 480, caloriesSource = CalorieSource.ESTIMATE).acceptsMeasuredCalories)
        assertTrue(session.copy(calories = 512, caloriesSource = CalorieSource.HEALTH_CONNECT).acceptsMeasuredCalories)
        assertTrue(session.copy(calories = null, caloriesSource = null).acceptsMeasuredCalories)
        // A source with no figure beside it is no figure, the user's cleared one apart.
        assertTrue(session.copy(calories = null, caloriesSource = CalorieSource.IMPORT).acceptsMeasuredCalories)
    }

    @Test
    fun `a measurement never replaces what the user gave, a file's figure or an unknown one`() {
        assertFalse(session.copy(calories = 450, caloriesSource = CalorieSource.USER).acceptsMeasuredCalories)
        assertFalse(session.copy(calories = null, caloriesSource = CalorieSource.USER).acceptsMeasuredCalories)
        assertFalse(session.copy(calories = 450, caloriesSource = CalorieSource.IMPORT).acceptsMeasuredCalories)
        assertFalse(session.copy(calories = 450, caloriesSource = null).acceptsMeasuredCalories)
    }
}
