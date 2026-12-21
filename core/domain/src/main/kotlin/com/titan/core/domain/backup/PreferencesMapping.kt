package com.titan.core.domain.backup

import com.titan.core.domain.backup.model.PlateStockPayload
import com.titan.core.domain.backup.model.PreferencesPayload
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
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** [UserPreferences] as it is written into an export. */
fun UserPreferences.toPayload(): PreferencesPayload =
    PreferencesPayload(
        unitSystem = unitSystem.name,
        theme = theme.name,
        defaultRestDurationSeconds = defaultRestDuration.inWholeSeconds,
        barWeight = barWeight,
        trainingGoal = trainingGoal.name,
        oneRepMaxFormula = oneRepMaxFormula.name,
        onboardingCompleted = onboardingCompleted,
        plateInventory = plateInventory?.stock?.map { PlateStockPayload(weight = it.weight, pairs = it.pairs) },
        fitnessLevel = fitnessLevel.name,
        customRepRangeMin = customRepRange.min,
        customRepRangeMax = customRepRange.max,
        customIncrement = customIncrement,
        warmupSuggestions = warmupSuggestions,
        weeklyWorkoutGoal = weeklyWorkoutGoal,
        autoOpenRestTimer = autoOpenRestTimer,
    )

/** The settings this payload describes, with anything unreadable replaced by its default. */
fun PreferencesPayload.toPreferences(): UserPreferences =
    UserPreferences(
        unitSystem = unitSystem.asEnumOr(UnitSystem.METRIC),
        theme = theme.asEnumOr(ThemePreference.SYSTEM),
        defaultRestDuration = defaultRestDurationSeconds.asRestDurationOrNull()
            ?: UserPreferences.DEFAULT_REST_DURATION,
        barWeight = barWeight.takeIf { it in 1..UserPreferences.MAX_BAR_WEIGHT } ?: UserPreferences.DEFAULT_BAR_WEIGHT,
        plateInventory = plateInventory?.toInventoryOrNull(),
        trainingGoal = trainingGoal.asEnumOr(TrainingGoal.STRENGTH),
        fitnessLevel = fitnessLevel.asEnumOr(FitnessLevel.BEGINNER),
        customRepRange = repRangeOrNull(customRepRangeMin, customRepRangeMax) ?: RepRange.DEFAULT_CUSTOM,
        customIncrement = customIncrement?.takeIf { it in 1..UserPreferences.MAX_CUSTOM_INCREMENT },
        oneRepMaxFormula = oneRepMaxFormula.asEnumOr(OneRepMaxFormula.EPLEY),
        warmupSuggestions = warmupSuggestions ?: DEFAULT_WARMUP_SUGGESTIONS,
        weeklyWorkoutGoal = weeklyWorkoutGoal?.takeIf { it in StreakCalculator.WEEKLY_GOAL_RANGE }
            ?: StreakCalculator.DEFAULT_WEEKLY_GOAL,
        autoOpenRestTimer = autoOpenRestTimer ?: DEFAULT_AUTO_OPEN_REST_TIMER,
        onboardingCompleted = onboardingCompleted,
    )

/** The range these two bounds describe, or null if they do not describe one. */
private fun repRangeOrNull(
    min: Int?,
    max: Int?,
): RepRange? {
    min ?: return null
    max ?: return null
    return try {
        RepRange(min = min, max = max)
    } catch (_: IllegalArgumentException) {
        null
    }
}

/** The rack these rows describe, or null if they do not describe one. */
private fun List<PlateStockPayload>.toInventoryOrNull(): PlateInventory? =
    try {
        PlateInventory.of(map { PlateStock(weight = it.weight, pairs = it.pairs) })
    } catch (_: IllegalArgumentException) {
        null
    }

/** These many seconds as a rest [UserPreferences] would accept, or null if it would not. */
private fun Long.asRestDurationOrNull(): Duration? =
    takeIf { it >= MIN_REST_SECONDS }?.seconds?.takeIf { it <= UserPreferences.MAX_REST_DURATION }

/** The constant of [T] named by this string, or [fallback] when this build has no such constant. */
private inline fun <reified T : Enum<T>> String?.asEnumOr(fallback: T): T =
    enumValues<T>().firstOrNull { it.name == this } ?: fallback

/** The shortest rest [UserPreferences] will accept. */
private const val MIN_REST_SECONDS = 1L

/** What an export with no `warmup_suggestions` key restores that setting to. */
private const val DEFAULT_WARMUP_SUGGESTIONS = true

/** What an export with no `auto_open_rest_timer` key restores that setting to. */
private const val DEFAULT_AUTO_OPEN_REST_TIMER = true
