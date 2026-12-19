package com.titan.core.domain.backup.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * The user's settings as they are written into an export. A settings restore must not be the thing that refuses
 * somebody's training history. [barWeight] is milligrams and [defaultRestDurationSeconds] is whole seconds, as in the
 * store.
 */
@Serializable
data class PreferencesPayload(
    @SerialName("unit_system") val unitSystem: String,
    @SerialName("theme") val theme: String,
    @SerialName("default_rest_duration_seconds") val defaultRestDurationSeconds: Long,
    @SerialName("bar_weight_milligrams") val barWeight: Long,
    @SerialName("training_goal") val trainingGoal: String,
    @SerialName("one_rep_max_formula") val oneRepMaxFormula: String,
    @SerialName("onboarding_completed") val onboardingCompleted: Boolean,
    /** The rack the user said they own, or null while they have never said. */
    @SerialName("plate_inventory_milligrams") val plateInventory: List<PlateStockPayload>? = null,
    /**
     * The user's fitness level, or null in a file written before the question existed — which reads back as the
     * default, `BEGINNER`.
     */
    @SerialName("fitness_level") val fitnessLevel: String? = null,
    /** The bottom and top of the rep range the CUSTOM goal targets, or null in a file from before the setting existed. */
    @SerialName("custom_rep_range_min") val customRepRangeMin: Int? = null,
    @SerialName("custom_rep_range_max") val customRepRangeMax: Int? = null,
    /** The weight the CUSTOM goal adds between sessions, in milligrams, or null. */
    @SerialName("custom_increment_milligrams") val customIncrement: Long? = null,
    /** Whether the warm-up and cool-down cards are offered, or null in a file from before the setting existed. */
    @SerialName("warmup_suggestions") val warmupSuggestions: Boolean? = null,
    /**
     * How many workouts a week make a week count towards the streak, or null in a file from before the setting existed.
     */
    @SerialName("weekly_workout_goal") val weeklyWorkoutGoal: Int? = null,
    /**
     * Whether the rest timer's sheet comes up on its own when a rest starts, or null in a file from before the setting
     * existed.
     */
    @SerialName("auto_open_rest_timer") val autoOpenRestTimer: Boolean? = null,
)

/** One denomination of [PreferencesPayload.plateInventory]: a plate weight in milligrams, and how many pairs of it. */
@Serializable
data class PlateStockPayload(
    @SerialName("weight_milligrams") val weight: Long,
    @SerialName("pairs") val pairs: Int,
)
