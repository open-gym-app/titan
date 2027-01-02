package com.titan.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import com.titan.core.data.di.UserPreferencesStore
import com.titan.core.domain.gamification.StreakCalculator
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.notification.ReminderPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateStock
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalTime
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The user's settings, in Preferences DataStore. Reads never fail: an unusable value reads as its default, one key at a
 * time. Writes reject bad values and throw [IOException].
 */
@Singleton
@Suppress("TooManyFunctions")
class UserPreferencesRepositoryImpl @Inject constructor(
    @param:UserPreferencesStore private val dataStore: DataStore<Preferences>,
) : UserPreferencesRepository {

    /** The settings, re-read on every change. A storage failure emits the defaults once, then retries. */
    override fun observe(): Flow<UserPreferences> =
        dataStore.data
            .retryWhen { cause, attempt ->
                if (cause !is IOException) return@retryWhen false
                if (attempt == 0L) emit(emptyPreferences())
                delay(RETRY_DELAY)
                true
            }
            .map(::toUserPreferences)
            .distinctUntilChanged()
            .conflate()

    override suspend fun setUnitSystem(unitSystem: UnitSystem) {
        dataStore.edit { it[UserPreferencesKeys.UNIT_SYSTEM] = unitSystem.name }
    }

    override suspend fun setTheme(theme: ThemePreference) {
        dataStore.edit { it[UserPreferencesKeys.THEME] = theme.name }
    }

    override suspend fun setDefaultRestDuration(duration: Duration) {
        require(duration.inWholeSeconds > 0 && duration <= UserPreferences.MAX_REST_DURATION) {
            "the default rest duration must be between one whole second and " +
                "${UserPreferences.MAX_REST_DURATION}, was $duration"
        }
        dataStore.edit { it[UserPreferencesKeys.REST_DURATION_SECONDS] = duration.inWholeSeconds }
    }

    override suspend fun setBarWeight(barWeight: Long) {
        require(barWeight in 1..UserPreferences.MAX_BAR_WEIGHT) {
            "the bar weight must be in 1..${UserPreferences.MAX_BAR_WEIGHT} mg, was $barWeight"
        }
        dataStore.edit { it[UserPreferencesKeys.BAR_WEIGHT] = barWeight }
    }

    /**
     * Stores the rack, or removes the key for null. An absent key derives the standard rack; an empty inventory means
     * the user has no plates.
     */
    override suspend fun setPlateInventory(inventory: PlateInventory?) {
        dataStore.edit { preferences ->
            if (inventory == null) {
                preferences.remove(UserPreferencesKeys.PLATE_INVENTORY)
            } else {
                preferences[UserPreferencesKeys.PLATE_INVENTORY] = inventory.encode()
            }
        }
    }

    /** Changes one size's count inside the store's transaction. */
    override suspend fun setPlatePairs(
        weight: Long,
        pairs: Int,
    ) {
        val edited = PlateStock(weight = weight, pairs = pairs)
        dataStore.edit { preferences ->
            val values = preferences.asMap()
            val stored = values.valueOrNull(UserPreferencesKeys.PLATE_INVENTORY)?.toPlateInventoryOrNull()
            val current = stored ?: PlateInventory.defaultFor(
                values.valueOrNull(UserPreferencesKeys.UNIT_SYSTEM).toEnumOrDefault(UserPreferences().unitSystem),
            )
            preferences[UserPreferencesKeys.PLATE_INVENTORY] =
                current.withPairs(edited.weight, edited.pairs).encode()
        }
    }

    override suspend fun setTrainingGoal(trainingGoal: TrainingGoal) {
        dataStore.edit { it[UserPreferencesKeys.TRAINING_GOAL] = trainingGoal.name }
    }

    override suspend fun setTrainingGoal(
        trainingGoal: TrainingGoal,
        customRepRange: RepRange?,
        customIncrement: Long?,
    ) {
        requireCustomIncrement(customIncrement)
        dataStore.edit { preferences ->
            preferences[UserPreferencesKeys.TRAINING_GOAL] = trainingGoal.name
            customRepRange?.let { preferences.putCustomRepRange(it) }
            customIncrement?.let { preferences[UserPreferencesKeys.CUSTOM_INCREMENT] = it }
        }
    }

    override suspend fun setFitnessLevel(fitnessLevel: FitnessLevel) {
        dataStore.edit { it[UserPreferencesKeys.FITNESS_LEVEL] = fitnessLevel.name }
    }

    /** Stores both ends of the range in one `edit`. */
    override suspend fun setCustomRepRange(range: RepRange) {
        dataStore.edit { it.putCustomRepRange(range) }
    }

    override suspend fun setCustomIncrement(milligrams: Long?) {
        requireCustomIncrement(milligrams)
        dataStore.edit {
            if (milligrams == null) {
                it.remove(UserPreferencesKeys.CUSTOM_INCREMENT)
            } else {
                it[UserPreferencesKeys.CUSTOM_INCREMENT] = milligrams
            }
        }
    }

    override suspend fun setOneRepMaxFormula(formula: OneRepMaxFormula) {
        dataStore.edit { it[UserPreferencesKeys.ONE_REP_MAX_FORMULA] = formula.name }
    }

    override suspend fun setWarmupSuggestions(enabled: Boolean) {
        dataStore.edit { it[UserPreferencesKeys.WARMUP_SUGGESTIONS] = enabled }
    }

    override suspend fun setAutoOpenRestTimer(enabled: Boolean) {
        dataStore.edit { it[UserPreferencesKeys.AUTO_OPEN_REST_TIMER] = enabled }
    }

    override suspend fun setWeeklyWorkoutGoal(goal: Int) {
        require(goal in StreakCalculator.WEEKLY_GOAL_RANGE) {
            "the weekly workout goal must be in ${StreakCalculator.WEEKLY_GOAL_RANGE}, was $goal"
        }
        dataStore.edit { it[UserPreferencesKeys.WEEKLY_WORKOUT_GOAL] = goal }
    }

    override suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { it[UserPreferencesKeys.ONBOARDING_COMPLETED] = completed }
    }

    override suspend fun setNotificationEnabled(
        kind: NotificationKind,
        enabled: Boolean,
    ) {
        dataStore.edit { it[UserPreferencesKeys.notificationKey(kind)] = enabled }
    }

    override suspend fun setNotificationPermissionRequested() {
        dataStore.edit { it[UserPreferencesKeys.NOTIFICATION_PERMISSION_REQUESTED] = true }
    }

    /**
     * Adds or removes one day of the schedule in one transaction, stored as sorted ISO day numbers: `1,3,5`. An empty
     * entry means the user cleared them all; a missing key means the default.
     */
    override suspend fun setReminderDay(
        day: DayOfWeek,
        enabled: Boolean,
    ) {
        dataStore.edit { preferences ->
            val stored = preferences.asMap().valueOrNull(UserPreferencesKeys.REMINDER_DAYS)?.toReminderDays()
                ?: ReminderPreferences.DEFAULT_DAYS
            val days = if (enabled) stored + day else stored - day
            preferences[UserPreferencesKeys.REMINDER_DAYS] =
                days.map(DayOfWeek::getValue).sorted().joinToString(REMINDER_DAY_SEPARATOR)
        }
    }

    /** The reminder's time, stored as minutes past midnight. */
    override suspend fun setReminderTime(time: LocalTime) {
        require(time.second == 0 && time.nano == 0) { "a reminder is set to the minute, was $time" }
        dataStore.edit { it[UserPreferencesKeys.REMINDER_TIME_MINUTES] = time.toSecondOfDay() / SECONDS_PER_MINUTE }
    }

    /** Empties the store, including keys this build doesn't know. */
    override suspend fun clear() {
        dataStore.edit { it.clear() }
    }

    private companion object {

        val RETRY_DELAY: Duration = 1.seconds
    }
}

/** The stored keys. Persisted, as are the enum names stored under them. */
private object UserPreferencesKeys {
    val UNIT_SYSTEM = stringPreferencesKey("unit_system")
    val THEME = stringPreferencesKey("theme")
    val REST_DURATION_SECONDS = longPreferencesKey("default_rest_duration_seconds")
    val BAR_WEIGHT = longPreferencesKey("bar_weight_milligrams")
    val PLATE_INVENTORY = stringPreferencesKey("plate_inventory_milligrams")
    val TRAINING_GOAL = stringPreferencesKey("training_goal")
    val FITNESS_LEVEL = stringPreferencesKey("fitness_level")
    val CUSTOM_REP_RANGE_MIN = intPreferencesKey("custom_rep_range_min")
    val CUSTOM_REP_RANGE_MAX = intPreferencesKey("custom_rep_range_max")
    val CUSTOM_INCREMENT = longPreferencesKey("custom_increment_milligrams")
    val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
    val ONE_REP_MAX_FORMULA = stringPreferencesKey("one_rep_max_formula")
    val WARMUP_SUGGESTIONS = booleanPreferencesKey("warmup_suggestions")
    val AUTO_OPEN_REST_TIMER = booleanPreferencesKey("auto_open_rest_timer")
    val WEEKLY_WORKOUT_GOAL = intPreferencesKey("weekly_workout_goal")
    val NOTIFICATION_PERMISSION_REQUESTED = booleanPreferencesKey("notification_permission_requested")
    val REMINDER_DAYS = stringPreferencesKey("reminder_days_iso")
    val REMINDER_TIME_MINUTES = intPreferencesKey("reminder_time_minutes")

    /** One key per kind, spelled out. */
    fun notificationKey(kind: NotificationKind) =
        when (kind) {
            NotificationKind.REMINDERS -> booleanPreferencesKey("notifications_reminders")
            NotificationKind.REST_TIMER -> booleanPreferencesKey("notifications_rest_timer")
            NotificationKind.SESSION -> booleanPreferencesKey("notifications_session")
            NotificationKind.PROGRESSION -> booleanPreferencesKey("notifications_progression")
        }
}

/** Refuses a custom step outside its bounds. */
private fun requireCustomIncrement(milligrams: Long?) =
    require(milligrams == null || milligrams in 1..UserPreferences.MAX_CUSTOM_INCREMENT) {
        "the custom increment must be in 1..${UserPreferences.MAX_CUSTOM_INCREMENT} mg or absent, was $milligrams"
    }

/** Puts both ends of [range]. */
private fun MutablePreferences.putCustomRepRange(range: RepRange) {
    this[UserPreferencesKeys.CUSTOM_REP_RANGE_MIN] = range.min
    this[UserPreferencesKeys.CUSTOM_REP_RANGE_MAX] = range.max
}

/**
 * The stored keys as [UserPreferences]. A key that is absent, of the wrong type, or holds a value the model refuses
 * reads as its default. Never throws.
 */
private fun toUserPreferences(stored: Preferences): UserPreferences {
    val defaults = UserPreferences()
    val values = stored.asMap()
    return UserPreferences(
        unitSystem = values.valueOrNull(UserPreferencesKeys.UNIT_SYSTEM).toEnumOrDefault(defaults.unitSystem),
        theme = values.valueOrNull(UserPreferencesKeys.THEME).toEnumOrDefault(defaults.theme),
        defaultRestDuration = values.valueOrNull(UserPreferencesKeys.REST_DURATION_SECONDS)
            ?.seconds
            ?.takeIf { it > Duration.ZERO && it <= UserPreferences.MAX_REST_DURATION }
            ?: defaults.defaultRestDuration,
        barWeight = values.valueOrNull(UserPreferencesKeys.BAR_WEIGHT)
            ?.takeIf { it in 1..UserPreferences.MAX_BAR_WEIGHT }
            ?: defaults.barWeight,
        plateInventory = values.valueOrNull(UserPreferencesKeys.PLATE_INVENTORY)?.toPlateInventoryOrNull(),
        trainingGoal = values.valueOrNull(UserPreferencesKeys.TRAINING_GOAL).toEnumOrDefault(defaults.trainingGoal),
        fitnessLevel = values.valueOrNull(UserPreferencesKeys.FITNESS_LEVEL).toEnumOrDefault(defaults.fitnessLevel),
        customRepRange = repRangeOrNull(
            min = values.valueOrNull(UserPreferencesKeys.CUSTOM_REP_RANGE_MIN),
            max = values.valueOrNull(UserPreferencesKeys.CUSTOM_REP_RANGE_MAX),
        ) ?: defaults.customRepRange,
        customIncrement = values.valueOrNull(UserPreferencesKeys.CUSTOM_INCREMENT)
            ?.takeIf { it in 1..UserPreferences.MAX_CUSTOM_INCREMENT },
        onboardingCompleted = values.valueOrNull(UserPreferencesKeys.ONBOARDING_COMPLETED)
            ?: defaults.onboardingCompleted,
        oneRepMaxFormula = values.valueOrNull(UserPreferencesKeys.ONE_REP_MAX_FORMULA)
            .toEnumOrDefault(defaults.oneRepMaxFormula),
        warmupSuggestions = values.valueOrNull(UserPreferencesKeys.WARMUP_SUGGESTIONS)
            ?: defaults.warmupSuggestions,
        autoOpenRestTimer = values.valueOrNull(UserPreferencesKeys.AUTO_OPEN_REST_TIMER)
            ?: defaults.autoOpenRestTimer,
        weeklyWorkoutGoal = values.valueOrNull(UserPreferencesKeys.WEEKLY_WORKOUT_GOAL)
            ?.takeIf { it in StreakCalculator.WEEKLY_GOAL_RANGE }
            ?: defaults.weeklyWorkoutGoal,
        notifications = values.toNotificationPreferences(defaults.notifications),
        reminders = values.toReminderPreferences(defaults.reminders),
    )
}

/** The value under [key], or null when there is none of that type. */
private inline fun <reified T : Any> Map<Preferences.Key<*>, Any>.valueOrNull(key: Preferences.Key<T>): T? =
    this[key] as? T

/** The range these ends describe, or null when one is missing or [RepRange] refuses them. */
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

/** The notification flags, each with its own default. */
private fun Map<Preferences.Key<*>, Any>.toNotificationPreferences(
    defaults: NotificationPreferences,
): NotificationPreferences =
    NotificationPreferences(
        enabled = NotificationKind.entries
            .filter { kind -> valueOrNull(UserPreferencesKeys.notificationKey(kind)) ?: (kind in defaults) }
            .toSet(),
        permissionRequested = valueOrNull(UserPreferencesKeys.NOTIFICATION_PERMISSION_REQUESTED)
            ?: defaults.permissionRequested,
    )

/**
 * The reminder schedule, each half with its own default. Days that can't be read are dropped; only an absent key takes
 * the default.
 */
private fun Map<Preferences.Key<*>, Any>.toReminderPreferences(defaults: ReminderPreferences): ReminderPreferences =
    ReminderPreferences(
        days = valueOrNull(UserPreferencesKeys.REMINDER_DAYS)?.toReminderDays() ?: defaults.days,
        timeOfDay = valueOrNull(UserPreferencesKeys.REMINDER_TIME_MINUTES)?.toTimeOfDayOrNull() ?: defaults.timeOfDay,
    )

/** `1,3,5` as the days it names, skipping anything that is not one of the seven. */
private fun String.toReminderDays(): Set<DayOfWeek> =
    split(REMINDER_DAY_SEPARATOR)
        .mapNotNull { it.toIntOrNull()?.takeIf { day -> day in DayOfWeek.MONDAY.value..DayOfWeek.SUNDAY.value } }
        .map(DayOfWeek::of)
        .toSet()

/** Minutes past midnight as a time, or null for a number that is not one of the day's. */
private fun Int.toTimeOfDayOrNull(): LocalTime? =
    takeIf { it in 0 until MINUTES_PER_DAY }?.let { LocalTime.ofSecondOfDay(it.toLong() * SECONDS_PER_MINUTE) }

private const val REMINDER_DAY_SEPARATOR = ","

private const val SECONDS_PER_MINUTE = 60

private const val MINUTES_PER_DAY = 24 * 60

/* `25000000x6;20000000x4`: each size's weight in milligrams, and how many pairs, heaviest first. */
private const val PLATE_SEPARATOR = ";"
private const val PAIRS_SEPARATOR = "x"

private fun PlateInventory.encode(): String =
    stock.joinToString(PLATE_SEPARATOR) { "${it.weight}$PAIRS_SEPARATOR${it.pairs}" }

/** The stored line as an inventory, or null when it is not one. Sizes out of order are repaired. */
private fun String.toPlateInventoryOrNull(): PlateInventory? =
    try {
        PlateInventory.of(
            split(PLATE_SEPARATOR)
                .filter { it.isNotEmpty() }
                .map { entry ->
                    val parts = entry.split(PAIRS_SEPARATOR)
                    require(parts.size == 2) { "a plate entry must be <milligrams>x<pairs>, was $entry" }
                    PlateStock(weight = parts[0].toLong(), pairs = parts[1].toInt())
                },
        )
    } catch (_: IllegalArgumentException) {
        null
    }

/** The entry this string names, or [default]. */
private inline fun <reified T : Enum<T>> String?.toEnumOrDefault(default: T): T =
    this?.let { name -> enumValues<T>().firstOrNull { it.name == name } } ?: default
