package com.titan.core.domain.fake

import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateStock
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.time.Duration

/** The settings store, in memory, refusing the values the real one refuses. */
class FakeUserPreferencesRepository(initial: UserPreferences = UserPreferences()) : UserPreferencesRepository {

    private val preferences = MutableStateFlow(initial)

    /** Thrown by every write. */
    var writeFailure: Throwable? = null

    /** Runs as each write begins, with the name of the method called. */
    var beforeWrite: suspend (method: String) -> Unit = {}

    val current: UserPreferences get() = preferences.value

    override fun observe(): Flow<UserPreferences> = preferences

    override suspend fun setUnitSystem(unitSystem: UnitSystem) =
        write("setUnitSystem") { it.copy(unitSystem = unitSystem) }

    override suspend fun setTheme(theme: ThemePreference) = write("setTheme") { it.copy(theme = theme) }

    override suspend fun setPlateInventory(inventory: PlateInventory?) =
        write("setPlateInventory") { it.copy(plateInventory = inventory) }

    override suspend fun setTrainingGoal(trainingGoal: TrainingGoal) =
        write("setTrainingGoal") { it.copy(trainingGoal = trainingGoal) }

    override suspend fun setTrainingGoal(
        trainingGoal: TrainingGoal,
        customRepRange: RepRange?,
        customIncrement: Long?,
    ) = write("setTrainingGoal") {
        it.copy(
            trainingGoal = trainingGoal,
            customRepRange = customRepRange ?: it.customRepRange,
            customIncrement = customIncrement ?: it.customIncrement,
        )
    }

    override suspend fun setFitnessLevel(fitnessLevel: FitnessLevel) =
        write("setFitnessLevel") { it.copy(fitnessLevel = fitnessLevel) }

    override suspend fun setCustomRepRange(range: RepRange) =
        write("setCustomRepRange") { it.copy(customRepRange = range) }

    override suspend fun setCustomIncrement(milligrams: Long?) =
        write("setCustomIncrement") { it.copy(customIncrement = milligrams) }

    override suspend fun setOneRepMaxFormula(formula: OneRepMaxFormula) =
        write("setOneRepMaxFormula") { it.copy(oneRepMaxFormula = formula) }

    override suspend fun setWarmupSuggestions(enabled: Boolean) =
        write("setWarmupSuggestions") { it.copy(warmupSuggestions = enabled) }

    override suspend fun setAutoOpenRestTimer(enabled: Boolean) =
        write("setAutoOpenRestTimer") { it.copy(autoOpenRestTimer = enabled) }

    override suspend fun setWeeklyWorkoutGoal(goal: Int) =
        write("setWeeklyWorkoutGoal") { it.copy(weeklyWorkoutGoal = goal) }

    override suspend fun setOnboardingCompleted(completed: Boolean) =
        write("setOnboardingCompleted") { it.copy(onboardingCompleted = completed) }

    override suspend fun setDefaultRestDuration(duration: Duration) {
        require(duration.isFinite() && duration.inWholeSeconds > 0) { "invalid rest: $duration" }
        write("setDefaultRestDuration") { it.copy(defaultRestDuration = duration) }
    }

    override suspend fun setBarWeight(barWeight: Long) {
        require(barWeight > 0) { "invalid bar weight: $barWeight" }
        write("setBarWeight") { it.copy(barWeight = barWeight) }
    }

    override suspend fun setPlatePairs(
        weight: Long,
        pairs: Int,
    ) {
        val edited = PlateStock(weight = weight, pairs = pairs)
        write("setPlatePairs") { it.copy(plateInventory = it.plates.withPairs(edited.weight, edited.pairs)) }
    }

    override suspend fun setNotificationEnabled(
        kind: NotificationKind,
        enabled: Boolean,
    ) = write("setNotificationEnabled") { it.copy(notifications = it.notifications.with(kind, enabled)) }

    override suspend fun setNotificationPermissionRequested() =
        write("setNotificationPermissionRequested") {
            it.copy(notifications = it.notifications.copy(permissionRequested = true))
        }

    override suspend fun setReminderDay(
        day: DayOfWeek,
        enabled: Boolean,
    ) = write("setReminderDay") {
        val days = it.reminders.days
        it.copy(reminders = it.reminders.copy(days = if (enabled) days + day else days - day))
    }

    override suspend fun setReminderTime(time: LocalTime) =
        write("setReminderTime") { it.copy(reminders = it.reminders.copy(timeOfDay = time)) }

    override suspend fun clear() = write("clear") { UserPreferences() }

    private suspend fun write(
        method: String,
        transform: (UserPreferences) -> UserPreferences,
    ) {
        beforeWrite(method)
        writeFailure?.let { throw it }
        preferences.update(transform)
    }
}
