package com.titan.core.domain.repository

import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.plate.PlateInventory
import kotlinx.coroutines.flow.Flow
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.time.Duration

/**
 * The user's settings, durable across process death and observable while the app runs. Every setter throws
 * [IOException] when the store cannot be written.
 */
@Suppress("TooManyFunctions")
interface UserPreferencesRepository {

    /** The current settings, re-emitted on every change. */
    fun observe(): Flow<UserPreferences>

    /**
     * Sets the unit system weights and distances are displayed in.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setUnitSystem(unitSystem: UnitSystem)

    /**
     * Sets the colour scheme.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setTheme(theme: ThemePreference)

    /**
     * Sets the rest a set gets by default, to whole-second resolution.
     *
     * @throws IllegalArgumentException if [duration] is under one whole second or longer than
     *   [UserPreferences.MAX_REST_DURATION].
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setDefaultRestDuration(duration: Duration)

    /**
     * Sets the empty barbell's weight, in milligrams.
     *
     * @throws IllegalArgumentException if [barWeight] is not positive, or is heavier than
     *   [UserPreferences.MAX_BAR_WEIGHT].
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setBarWeight(barWeight: Long)

    /**
     * Records the plates the user can reach, or null to go back to the standard rack for their unit system.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setPlateInventory(inventory: PlateInventory?)

    /**
     * Records how many pairs of one plate size the user has, leaving every other size alone.
     *
     * @throws IllegalArgumentException if [weight] is not a weight a plate may have, or [pairs] is not a count one may
     *   be held in.
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setPlatePairs(
        weight: Long,
        pairs: Int,
    )

    /**
     * Sets the training goal.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setTrainingGoal(trainingGoal: TrainingGoal)

    /**
     * Sets the training goal with the CUSTOM rep range and step, in milligrams, in one write. A null range or step
     * leaves the stored one.
     *
     * @throws IllegalArgumentException if [customIncrement] is zero or negative, or is more than
     *   [com.titan.core.domain.model.UserPreferences.MAX_CUSTOM_INCREMENT].
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setTrainingGoal(
        trainingGoal: TrainingGoal,
        customRepRange: RepRange?,
        customIncrement: Long?,
    )

    /**
     * Sets the fitness level.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setFitnessLevel(fitnessLevel: FitnessLevel)

    /**
     * Sets the rep range the next-load engine targets under the CUSTOM goal.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setCustomRepRange(range: RepRange)

    /**
     * Sets the weight the next-load engine adds under the CUSTOM goal, in milligrams, or null to go back to the rack's
     * own smallest step.
     *
     * @throws IllegalArgumentException if [milligrams] is zero or negative, or is more than
     *   [com.titan.core.domain.model.UserPreferences.MAX_CUSTOM_INCREMENT].
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setCustomIncrement(milligrams: Long?)

    /**
     * Sets which formula estimates a one-rep max from a set that was not one.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setOneRepMaxFormula(formula: OneRepMaxFormula)

    /**
     * Switches the warm-up and cool-down cards on or off.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setWarmupSuggestions(enabled: Boolean)

    /**
     * Sets whether the rest timer's sheet comes up on its own when a rest starts.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setAutoOpenRestTimer(enabled: Boolean)

    /**
     * Sets how many workouts a week make a week count towards the streak.
     *
     * @throws IllegalArgumentException if [goal] is outside
     *   [com.titan.core.domain.gamification.StreakCalculator.WEEKLY_GOAL_RANGE].
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setWeeklyWorkoutGoal(goal: Int)

    /**
     * Puts every setting back to the default a fresh install reads, in one write.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun clear()

    /**
     * Records whether onboarding has been completed.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setOnboardingCompleted(completed: Boolean)

    /**
     * Records whether the user wants notifications of [kind].
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setNotificationEnabled(
        kind: NotificationKind,
        enabled: Boolean,
    )

    /**
     * Records that the system's notification permission prompt has been shown once.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setNotificationPermissionRequested()

    /**
     * Records whether the workout reminder fires on [day], leaving the other six alone.
     *
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setReminderDay(
        day: DayOfWeek,
        enabled: Boolean,
    )

    /**
     * Records the time of day the workout reminder fires at.
     *
     * @throws IllegalArgumentException if [time] carries seconds or nanoseconds.
     * @throws IOException if the settings cannot be written.
     */
    suspend fun setReminderTime(time: LocalTime)
}
