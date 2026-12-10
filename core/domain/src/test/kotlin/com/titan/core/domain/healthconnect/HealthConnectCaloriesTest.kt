package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.CalorieSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class HealthConnectCaloriesTest {

    @Test
    fun `a figure over a span that ends after it starts is accepted`() {
        val calories = HealthConnectCalories(
            startedAt = 1_000L,
            endedAt = 2_000L,
            kilocalories = 1,
            source = CalorieSource.ESTIMATE,
        )

        assertEquals(1, calories.kilocalories)
    }

    @Test
    fun `a span that ends where it starts is refused, as the session's is`() {
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectCalories(startedAt = 1_000L, endedAt = 1_000L, kilocalories = 300, source = null)
        }
    }

    @Test
    fun `no energy is nothing to write`() {
        // The sync removes the record instead; a record of zero would still count as a workout's figure.
        assertThrows(IllegalArgumentException::class.java) {
            HealthConnectCalories(startedAt = 1_000L, endedAt = 2_000L, kilocalories = 0, source = null)
        }
    }
}
