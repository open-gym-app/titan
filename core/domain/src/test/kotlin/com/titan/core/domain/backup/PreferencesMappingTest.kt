package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.PlateStockPayload
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateStock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.time.Duration.Companion.seconds

/** Settings out and back, and every way a stored value can be unreadable. */
class PreferencesMappingTest {

    @Test
    fun `settings survive a round trip unchanged`() {
        val preferences = UserPreferences(
            unitSystem = UnitSystem.IMPERIAL,
            theme = ThemePreference.DARK,
            defaultRestDuration = 120.seconds,
            barWeight = 45_000_000,
            plateInventory = PlateInventory.of(listOf(PlateStock(weight = 20_000_000, pairs = 4))),
            trainingGoal = TrainingGoal.HYPERTROPHY,
            fitnessLevel = FitnessLevel.ADVANCED,
            customRepRange = RepRange(6, 10),
            customIncrement = 1_250_000,
            oneRepMaxFormula = OneRepMaxFormula.BRZYCKI,
            warmupSuggestions = false,
            autoOpenRestTimer = false,
            weeklyWorkoutGoal = 3,
            onboardingCompleted = true,
        )

        assertEquals(preferences, preferences.toPayload().toPreferences())
    }

    @Test
    fun `a file written before the rest timer switch existed restores it on`() {
        val payload = UserPreferences(autoOpenRestTimer = false).toPayload().copy(autoOpenRestTimer = null)

        assertTrue(payload.toPreferences().autoOpenRestTimer)
    }

    @Test
    fun `a file written before the weekly goal existed restores the default goal`() {
        val payload = UserPreferences().toPayload().copy(weeklyWorkoutGoal = null)

        assertEquals(StreakCalculator.DEFAULT_WEEKLY_GOAL, payload.toPreferences().weeklyWorkoutGoal)
    }

    @Test
    fun `a weekly goal the model refuses restores the default rather than throwing`() {
        val payload = UserPreferences().toPayload().copy(weeklyWorkoutGoal = 0)

        assertEquals(StreakCalculator.DEFAULT_WEEKLY_GOAL, payload.toPreferences().weeklyWorkoutGoal)
    }

    @Test
    fun `a fresh install's defaults survive a round trip unchanged`() {
        val preferences = UserPreferences()

        assertEquals(preferences, preferences.toPayload().toPreferences())
    }

    @Test
    fun `an unchosen plate rack stays unchosen`() {
        val payload = UserPreferences(plateInventory = null).toPayload()

        assertNull(payload.plateInventory)
        assertNull(payload.toPreferences().plateInventory)
    }

    @Test
    fun `a chosen rack keeps its order and its counts`() {
        val rack = PlateInventory.of(
            listOf(PlateStock(weight = 10_000_000, pairs = 2), PlateStock(weight = 20_000_000, pairs = 4)),
        )

        val restored = UserPreferences(plateInventory = rack).toPayload().toPreferences().plateInventory

        assertEquals(rack, restored)
        assertEquals(listOf(20_000_000L, 10_000_000L), restored?.stock?.map { it.weight })
    }

    @Test
    fun `a unit system this build does not have falls back to metric`() {
        val payload = samplePreferences().copy(unitSystem = "FURLONGS")

        assertEquals(UnitSystem.METRIC, payload.toPreferences().unitSystem)
    }

    @Test
    fun `a theme this build does not have falls back to the system one`() {
        val payload = samplePreferences().copy(theme = "AMOLED")

        assertEquals(ThemePreference.SYSTEM, payload.toPreferences().theme)
    }

    @Test
    fun `a training goal this build does not have falls back to strength`() {
        val payload = samplePreferences().copy(trainingGoal = "LOOKING_GOOD")

        assertEquals(TrainingGoal.STRENGTH, payload.toPreferences().trainingGoal)
    }

    @Test
    fun `a fitness level this build does not have falls back to beginner`() {
        val payload = samplePreferences().copy(fitnessLevel = "ELITE")

        assertEquals(FitnessLevel.BEGINNER, payload.toPreferences().fitnessLevel)
    }

    @Test
    fun `a file written before the fitness level existed restores as a beginner`() {
        val payload = samplePreferences().copy(fitnessLevel = null)

        assertEquals(FitnessLevel.BEGINNER, payload.toPreferences().fitnessLevel)
    }

    @Test
    fun `the fitness level is written by name, so a file from this build carries it`() {
        val payload = UserPreferences(fitnessLevel = FitnessLevel.INTERMEDIATE).toPayload()

        assertEquals("INTERMEDIATE", payload.fitnessLevel)
    }

    @Test
    fun `the custom range and step are written under the store's keys`() {
        val payload = UserPreferences(customRepRange = RepRange(6, 10), customIncrement = 1_250_000).toPayload()

        assertEquals(6, payload.customRepRangeMin)
        assertEquals(10, payload.customRepRangeMax)
        assertEquals(1_250_000L, payload.customIncrement)
    }

    @Test
    fun `a file written before the custom range existed restores the default range`() {
        val payload = samplePreferences().copy(customRepRangeMin = null, customRepRangeMax = null)

        assertEquals(RepRange.DEFAULT_CUSTOM, payload.toPreferences().customRepRange)
    }

    @Test
    fun `a custom range with one end missing restores the default range`() {
        assertEquals(
            RepRange.DEFAULT_CUSTOM,
            samplePreferences().copy(customRepRangeMax = null).toPreferences().customRepRange,
        )
        assertEquals(
            RepRange.DEFAULT_CUSTOM,
            samplePreferences().copy(customRepRangeMin = null).toPreferences().customRepRange,
        )
    }

    @Test
    fun `a custom range the model refuses restores the default range rather than throwing`() {
        assertEquals(
            RepRange.DEFAULT_CUSTOM,
            samplePreferences().copy(customRepRangeMin = 12, customRepRangeMax = 8).toPreferences().customRepRange,
        )
        assertEquals(
            RepRange.DEFAULT_CUSTOM,
            samplePreferences().copy(customRepRangeMin = 0).toPreferences().customRepRange,
        )
    }

    @Test
    fun `an unset custom increment stays unset`() {
        val payload = UserPreferences(customIncrement = null).toPayload()

        assertNull(payload.customIncrement)
        assertNull(payload.toPreferences().customIncrement)
    }

    @Test
    fun `a custom increment of nothing restores as unset rather than throwing`() {
        assertNull(samplePreferences().copy(customIncrement = 0).toPreferences().customIncrement)
        assertNull(samplePreferences().copy(customIncrement = -1).toPreferences().customIncrement)
    }

    @Test
    fun `a one-rep-max formula this build does not have falls back to Epley`() {
        val payload = samplePreferences().copy(oneRepMaxFormula = "LOMBARDI")

        assertEquals(OneRepMaxFormula.EPLEY, payload.toPreferences().oneRepMaxFormula)
    }

    @Test
    fun `a rest of zero seconds falls back to the default rather than throwing`() {
        val payload = samplePreferences().copy(defaultRestDurationSeconds = 0)

        assertEquals(UserPreferences.DEFAULT_REST_DURATION, payload.toPreferences().defaultRestDuration)
    }

    @Test
    fun `a negative rest falls back to the default`() {
        val payload = samplePreferences().copy(defaultRestDurationSeconds = -30)

        assertEquals(UserPreferences.DEFAULT_REST_DURATION, payload.toPreferences().defaultRestDuration)
    }

    @Test
    fun `a rest longer than a duration can hold falls back to the default`() {
        val payload = samplePreferences().copy(defaultRestDurationSeconds = Long.MAX_VALUE)

        assertEquals(UserPreferences.DEFAULT_REST_DURATION, payload.toPreferences().defaultRestDuration)
    }

    @Test
    fun `a rest longer than a day falls back to the default`() {
        val dayAndASecond = UserPreferences.MAX_REST_DURATION.inWholeSeconds + 1

        assertEquals(
            UserPreferences.DEFAULT_REST_DURATION,
            samplePreferences().copy(defaultRestDurationSeconds = dayAndASecond).toPreferences().defaultRestDuration,
        )
        assertEquals(
            UserPreferences.DEFAULT_REST_DURATION,
            samplePreferences().copy(defaultRestDurationSeconds = 4_000_000_000_000_000).toPreferences()
                .defaultRestDuration,
        )
    }

    @Test
    fun `a rest of exactly a day is kept`() {
        val day = UserPreferences.MAX_REST_DURATION.inWholeSeconds

        assertEquals(
            UserPreferences.MAX_REST_DURATION,
            samplePreferences().copy(defaultRestDurationSeconds = day).toPreferences().defaultRestDuration,
        )
    }

    @Test
    fun `the shortest rest and the lightest bar and step are kept`() {
        val restored = samplePreferences().copy(defaultRestDurationSeconds = 1, barWeight = 1, customIncrement = 1)
            .toPreferences()

        assertEquals(1.seconds, restored.defaultRestDuration)
        assertEquals(1L, restored.barWeight)
        assertEquals(1L, restored.customIncrement)
    }

    @Test
    fun `a bar heavier than the heaviest set falls back to the Olympic bar`() {
        val payload = samplePreferences().copy(barWeight = UserPreferences.MAX_BAR_WEIGHT + 1)

        assertEquals(UserPreferences.DEFAULT_BAR_WEIGHT, payload.toPreferences().barWeight)
        assertEquals(
            UserPreferences.MAX_BAR_WEIGHT,
            samplePreferences().copy(barWeight = UserPreferences.MAX_BAR_WEIGHT).toPreferences().barWeight,
        )
    }

    @Test
    fun `a custom increment heavier than the heaviest set restores as unset`() {
        assertNull(samplePreferences().copy(customIncrement = Long.MAX_VALUE).toPreferences().customIncrement)
        assertEquals(
            UserPreferences.MAX_CUSTOM_INCREMENT,
            samplePreferences().copy(customIncrement = UserPreferences.MAX_CUSTOM_INCREMENT).toPreferences()
                .customIncrement,
        )
    }

    @Test
    fun `a bar of no weight falls back to the Olympic bar`() {
        val payload = samplePreferences().copy(barWeight = 0)

        assertEquals(UserPreferences.DEFAULT_BAR_WEIGHT, payload.toPreferences().barWeight)
    }

    @Test
    fun `a negative bar weight falls back to the Olympic bar`() {
        val payload = samplePreferences().copy(barWeight = -1)

        assertEquals(UserPreferences.DEFAULT_BAR_WEIGHT, payload.toPreferences().barWeight)
    }

    @Test
    fun `a plate outside the weights a plate may have leaves the rack unchosen`() {
        val payload = samplePreferences().copy(plateInventory = listOf(PlateStockPayload(weight = 1, pairs = 2)))

        assertNull(payload.toPreferences().plateInventory)
    }

    @Test
    fun `a plate count no rack could hold leaves the rack unchosen`() {
        val payload = samplePreferences().copy(
            plateInventory = listOf(PlateStockPayload(weight = 20_000_000, pairs = 999)),
        )

        assertNull(payload.toPreferences().plateInventory)
    }

    @Test
    fun `more denominations than an inventory admits leaves the rack unchosen`() {
        val tooMany = (1..PlateInventory.MAX_DENOMINATIONS + 1).map {
            PlateStockPayload(weight = it * 1_000_000L, pairs = 1)
        }

        assertNull(samplePreferences().copy(plateInventory = tooMany).toPreferences().plateInventory)
    }

    @Test
    fun `a rack written out of order is put back in order`() {
        val payload = samplePreferences().copy(
            plateInventory = listOf(
                PlateStockPayload(weight = 10_000_000, pairs = 2),
                PlateStockPayload(weight = 20_000_000, pairs = 4),
            ),
        )

        assertEquals(listOf(20_000_000L, 10_000_000L), payload.toPreferences().plateInventory?.stock?.map { it.weight })
    }

    @Test
    fun `a rest is carried to the second`() {
        val payload = UserPreferences(defaultRestDuration = 90.seconds).toPayload()

        assertEquals(90L, payload.defaultRestDurationSeconds)
    }

    @Test
    fun `enum settings travel as their names`() {
        val payload = UserPreferences(unitSystem = UnitSystem.IMPERIAL, theme = ThemePreference.LIGHT).toPayload()

        assertEquals("IMPERIAL", payload.unitSystem)
        assertEquals("LIGHT", payload.theme)
    }
}
