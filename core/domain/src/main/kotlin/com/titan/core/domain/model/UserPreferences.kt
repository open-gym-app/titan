package com.titan.core.domain.model

import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.validation.SetValidator
import kotlin.time.Duration
import kotlin.time.Duration.Companion.days
import kotlin.time.Duration.Companion.seconds

/** Every setting the user can change, as one value. */
data class UserPreferences(
    /** Whether weights and distances are shown in metric or imperial units. */
    val unitSystem: UnitSystem = UnitSystem.METRIC,

    /** Which colour scheme to render in. */
    val theme: ThemePreference = ThemePreference.SYSTEM,

    /**
     * The rest a set gets when nothing more specific applies, seeding
     * [com.titan.core.domain.timer.RestTimerController.start]. Must be a whole number of seconds, from one to
     * [MAX_REST_DURATION].
     */
    val defaultRestDuration: Duration = DEFAULT_REST_DURATION,

    /**
     * The weight of the empty barbell the plate calculator works up from, in milligrams. Positive, and at most
     * [MAX_BAR_WEIGHT].
     */
    val barWeight: Long = DEFAULT_BAR_WEIGHT,

    /** The plates the user can reach, or null while they have never said. */
    val plateInventory: PlateInventory? = null,

    /** What the user says they are training for. */
    val trainingGoal: TrainingGoal = TrainingGoal.STRENGTH,

    /** How experienced a lifter the user says they are. */
    val fitnessLevel: FitnessLevel = FitnessLevel.BEGINNER,

    /** The rep range a next-load suggestion targets when [trainingGoal] is [TrainingGoal.CUSTOM]. */
    val customRepRange: RepRange = RepRange.DEFAULT_CUSTOM,

    /**
     * How much weight a next-load suggestion adds when [trainingGoal] is [TrainingGoal.CUSTOM], in milligrams, or null
     * for the goal's default. Positive, and at most [MAX_CUSTOM_INCREMENT].
     */
    val customIncrement: Long? = null,

    /** Which formula estimates a one-rep max from a set that was not one. */
    val oneRepMaxFormula: OneRepMaxFormula = OneRepMaxFormula.EPLEY,

    /** Whether the active session offers a warm-up and a cool-down. */
    val warmupSuggestions: Boolean = true,

    /**
     * Whether the rest timer's sheet comes up on its own when a rest starts after a set, or comes back up when a
     * workout is reopened mid-rest.
     */
    val autoOpenRestTimer: Boolean = true,

    /** How many workouts a week the user means to do. */
    val weeklyWorkoutGoal: Int = StreakCalculator.DEFAULT_WEEKLY_GOAL,

    /** Whether the user has been through onboarding. */
    val onboardingCompleted: Boolean = false,

    /** Which kinds of notification the user has agreed to. */
    val notifications: NotificationPreferences = NotificationPreferences(),

    /** When the workout reminder fires, if the user has switched it on. */
    val reminders: ReminderPreferences = ReminderPreferences(),
) {
    init {
        require(defaultRestDuration >= 1.seconds && defaultRestDuration <= MAX_REST_DURATION) {
            "the default rest duration must be between one second and $MAX_REST_DURATION, was $defaultRestDuration"
        }
        require(defaultRestDuration.inWholeSeconds.seconds == defaultRestDuration) {
            "the default rest duration must be a whole number of seconds, was $defaultRestDuration"
        }
        require(barWeight in 1..MAX_BAR_WEIGHT) { "the bar weight must be in 1..$MAX_BAR_WEIGHT mg, was $barWeight" }
        require(customIncrement == null || customIncrement in 1..MAX_CUSTOM_INCREMENT) {
            "the custom increment must be in 1..$MAX_CUSTOM_INCREMENT mg or absent, was $customIncrement"
        }
        require(weeklyWorkoutGoal in StreakCalculator.WEEKLY_GOAL_RANGE) {
            "the weekly workout goal must be in ${StreakCalculator.WEEKLY_GOAL_RANGE}, was $weeklyWorkoutGoal"
        }
    }

    /**
     * The rep range the next-load engine targets: the constant for the goal, or the user's own range under
     * [TrainingGoal.CUSTOM].
     */
    val repRange: RepRange
        get() = when (trainingGoal) {
            TrainingGoal.STRENGTH -> RepRange.STRENGTH
            TrainingGoal.HYPERTROPHY -> RepRange.HYPERTROPHY
            TrainingGoal.ENDURANCE -> RepRange.ENDURANCE
            TrainingGoal.CUSTOM -> customRepRange
        }

    /** The rack to load from: what the user said they own, or the standard set for [unitSystem]. */
    val plates: PlateInventory get() = plateInventory ?: PlateInventory.defaultFor(unitSystem)

    companion object {

        /** The rest a set gets before the user has ever said otherwise. */
        val DEFAULT_REST_DURATION: Duration = 180.seconds

        /** An Olympic barbell, 20 kg, in milligrams. */
        const val DEFAULT_BAR_WEIGHT: Long = 20_000_000L

        /** The longest [defaultRestDuration]: one day. */
        val MAX_REST_DURATION: Duration = 1.days

        /** The heaviest [barWeight], in milligrams: `SetValidator.WEIGHT_MAX_MG`, ten tonnes. */
        const val MAX_BAR_WEIGHT: Long = SetValidator.WEIGHT_MAX_MG

        /** The largest [customIncrement], in milligrams. */
        const val MAX_CUSTOM_INCREMENT: Long = SetValidator.WEIGHT_MAX_MG
    }
}
