package com.titan.core.data.repository

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.preferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.plate.PlateInventory
import com.titan.core.domain.plate.PlateStock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException
import java.time.DayOfWeek
import java.time.LocalTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** [UserPreferencesRepositoryImpl] against a real Preferences DataStore over a real file. */
class UserPreferencesRepositoryImplTest {

    @get:Rule
    val temporaryFolder = TemporaryFolder()

    /** The one file every store in a test shares. */
    private val storeFile: File get() = File(temporaryFolder.root, "user-preferences.preferences_pb")

    @Test
    fun `a fresh install reads the defaults, with nothing ever written`() =
        withStore { repository ->
            val preferences = repository.observe().first()

            assertEquals(UnitSystem.METRIC, preferences.unitSystem)
            assertEquals(ThemePreference.SYSTEM, preferences.theme)
            assertEquals(180.seconds, preferences.defaultRestDuration)
            assertEquals(20_000_000L, preferences.barWeight)
            assertEquals(TrainingGoal.STRENGTH, preferences.trainingGoal)
            assertEquals(FitnessLevel.BEGINNER, preferences.fitnessLevel)
            assertEquals(OneRepMaxFormula.EPLEY, preferences.oneRepMaxFormula)
            assertFalse(preferences.onboardingCompleted)
            assertNull(preferences.plateInventory)
        }

    @Test
    fun `each setter writes its own preference and reads it back`() =
        withStore { repository ->
            repository.setUnitSystem(UnitSystem.IMPERIAL)
            assertEquals(UnitSystem.IMPERIAL, repository.observe().first().unitSystem)

            repository.setTheme(ThemePreference.DARK)
            assertEquals(ThemePreference.DARK, repository.observe().first().theme)

            repository.setDefaultRestDuration(120.seconds)
            assertEquals(120.seconds, repository.observe().first().defaultRestDuration)

            repository.setBarWeight(15_000_000)
            assertEquals(15_000_000L, repository.observe().first().barWeight)

            repository.setPlateInventory(HOME_RACK)
            assertEquals(HOME_RACK, repository.observe().first().plateInventory)

            repository.setTrainingGoal(TrainingGoal.HYPERTROPHY)
            assertEquals(TrainingGoal.HYPERTROPHY, repository.observe().first().trainingGoal)

            repository.setFitnessLevel(FitnessLevel.INTERMEDIATE)
            assertEquals(FitnessLevel.INTERMEDIATE, repository.observe().first().fitnessLevel)

            repository.setCustomRepRange(RepRange(6, 10))
            assertEquals(RepRange(6, 10), repository.observe().first().customRepRange)

            repository.setCustomIncrement(1_250_000)
            assertEquals(1_250_000L, repository.observe().first().customIncrement)

            repository.setCustomIncrement(null)
            assertNull(repository.observe().first().customIncrement)

            repository.setOneRepMaxFormula(OneRepMaxFormula.BRZYCKI)
            assertEquals(OneRepMaxFormula.BRZYCKI, repository.observe().first().oneRepMaxFormula)

            repository.setWarmupSuggestions(false)
            assertFalse(repository.observe().first().warmupSuggestions)

            repository.setAutoOpenRestTimer(false)
            assertFalse(repository.observe().first().autoOpenRestTimer)

            repository.setWeeklyWorkoutGoal(3)
            assertEquals(3, repository.observe().first().weeklyWorkoutGoal)

            repository.setOnboardingCompleted(true)
            assertTrue(repository.observe().first().onboardingCompleted)
        }

    @Test
    fun `a setter leaves every other preference alone`() =
        withStore { repository ->
            repository.setUnitSystem(UnitSystem.IMPERIAL)
            repository.setBarWeight(15_000_000)

            repository.setTheme(ThemePreference.LIGHT)

            val preferences = repository.observe().first()
            assertEquals(UnitSystem.IMPERIAL, preferences.unitSystem)
            assertEquals(15_000_000L, preferences.barWeight)
        }

    @Test
    fun `a collector that arrives after the write still sees the current value`() =
        withStore { repository ->
            repository.setUnitSystem(UnitSystem.IMPERIAL)

            assertEquals(UnitSystem.IMPERIAL, repository.observe().first().unitSystem)
        }

    @Test
    fun `observe re-emits on every change`() =
        withStore { repository ->
            val seen = mutableListOf<UserPreferences>()
            val collector = launch { repository.observe().toList(seen) }
            awaitEmissions(seen, count = 1)

            repository.setTheme(ThemePreference.DARK)
            awaitEmissions(seen, count = 2)
            repository.setUnitSystem(UnitSystem.IMPERIAL)
            awaitEmissions(seen, count = 3)
            collector.cancel()

            assertEquals(
                listOf(
                    UserPreferences(),
                    UserPreferences(theme = ThemePreference.DARK),
                    UserPreferences(theme = ThemePreference.DARK, unitSystem = UnitSystem.IMPERIAL),
                ),
                seen,
            )
        }

    @Test
    fun `a write that changes nothing publishes nothing`() =
        withStore { repository ->
            val seen = mutableListOf<UserPreferences>()
            val collector = launch { repository.observe().toList(seen) }
            awaitEmissions(seen, count = 1)

            repository.setTheme(ThemePreference.SYSTEM)
            quiesce()
            repository.setUnitSystem(UnitSystem.IMPERIAL)
            awaitEmissions(seen, count = 2)
            quiesce()
            collector.cancel()

            assertEquals(
                listOf(UserPreferences(), UserPreferences(unitSystem = UnitSystem.IMPERIAL)),
                seen,
            )
        }

    @Test
    fun `concurrent writes to different preferences do not clobber each other`() =
        withStore { repository ->
            listOf(
                async(Dispatchers.IO) { repository.setUnitSystem(UnitSystem.IMPERIAL) },
                async(Dispatchers.IO) { repository.setTheme(ThemePreference.DARK) },
                async(Dispatchers.IO) { repository.setDefaultRestDuration(45.seconds) },
                async(Dispatchers.IO) { repository.setBarWeight(15_000_000) },
                async(Dispatchers.IO) { repository.setTrainingGoal(TrainingGoal.ENDURANCE) },
                async(Dispatchers.IO) { repository.setFitnessLevel(FitnessLevel.ADVANCED) },
                async(Dispatchers.IO) { repository.setOnboardingCompleted(true) },
            ).awaitAll()

            assertEquals(
                UserPreferences(
                    unitSystem = UnitSystem.IMPERIAL,
                    theme = ThemePreference.DARK,
                    defaultRestDuration = 45.seconds,
                    barWeight = 15_000_000,
                    trainingGoal = TrainingGoal.ENDURANCE,
                    fitnessLevel = FitnessLevel.ADVANCED,
                    onboardingCompleted = true,
                ),
                repository.observe().first(),
            )
        }

    @Test
    fun `concurrent writes to the same preference leave one of them stored, not a mix`() =
        withStore { repository ->
            val written = listOf(30, 60, 90, 120).map { it.seconds }

            written.map { duration -> async(Dispatchers.IO) { repository.setDefaultRestDuration(duration) } }
                .awaitAll()

            assertTrue(repository.observe().first().defaultRestDuration in written)
        }

    @Test
    fun `the goal is stored with its range and step, and a null leaves the stored one`() =
        withStore { repository ->
            repository.setTrainingGoal(TrainingGoal.CUSTOM, RepRange(6, 10), 1_250_000)
            repository.setTrainingGoal(TrainingGoal.STRENGTH, null, null)

            assertEquals(
                UserPreferences(
                    trainingGoal = TrainingGoal.STRENGTH,
                    customRepRange = RepRange(6, 10),
                    customIncrement = 1_250_000,
                ),
                repository.observe().first(),
            )
        }

    @Test
    fun `a goal with a refused step stores nothing`() =
        withStore { repository ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setTrainingGoal(TrainingGoal.CUSTOM, RepRange(6, 10), 0) }
            }

            assertEquals(UserPreferences(), repository.observe().first())
        }

    @Test
    fun `every preference survives process death`() {
        withStore { repository ->
            repository.setUnitSystem(UnitSystem.IMPERIAL)
            repository.setTheme(ThemePreference.DARK)
            repository.setDefaultRestDuration(150.seconds)
            repository.setBarWeight(15_000_000)
            repository.setPlateInventory(HOME_RACK)
            repository.setTrainingGoal(TrainingGoal.CUSTOM)
            repository.setFitnessLevel(FitnessLevel.ADVANCED)
            repository.setCustomRepRange(RepRange(6, 10))
            repository.setCustomIncrement(1_250_000)
            repository.setOneRepMaxFormula(OneRepMaxFormula.BRZYCKI)
            repository.setOnboardingCompleted(true)
            repository.setNotificationEnabled(NotificationKind.REST_TIMER, false)
            repository.setNotificationEnabled(NotificationKind.PROGRESSION, true)
            repository.setNotificationPermissionRequested()
        }

        withStore { repository ->
            assertEquals(
                UserPreferences(
                    unitSystem = UnitSystem.IMPERIAL,
                    theme = ThemePreference.DARK,
                    defaultRestDuration = 150.seconds,
                    barWeight = 15_000_000,
                    plateInventory = HOME_RACK,
                    trainingGoal = TrainingGoal.CUSTOM,
                    fitnessLevel = FitnessLevel.ADVANCED,
                    customRepRange = RepRange(6, 10),
                    customIncrement = 1_250_000,
                    oneRepMaxFormula = OneRepMaxFormula.BRZYCKI,
                    onboardingCompleted = true,
                    notifications = NotificationPreferences(
                        enabled = setOf(NotificationKind.PROGRESSION),
                        permissionRequested = true,
                    ),
                ),
                repository.observe().first(),
            )
        }
    }

    @Test
    fun `a preference written in one process is still there after another writes a different one`() {
        withStore { repository -> repository.setBarWeight(25_000_000) }
        withStore { repository -> repository.setTheme(ThemePreference.LIGHT) }

        withStore { repository ->
            val preferences = repository.observe().first()
            assertEquals(25_000_000L, preferences.barWeight)
            assertEquals(ThemePreference.LIGHT, preferences.theme)
        }
    }

    @Test
    fun `clear puts every preference back to its default`() =
        withStore { repository ->
            repository.setUnitSystem(UnitSystem.IMPERIAL)
            repository.setTheme(ThemePreference.DARK)
            repository.setDefaultRestDuration(150.seconds)
            repository.setBarWeight(15_000_000)
            repository.setPlateInventory(HOME_RACK)
            repository.setTrainingGoal(TrainingGoal.CUSTOM)
            repository.setFitnessLevel(FitnessLevel.ADVANCED)
            repository.setCustomRepRange(RepRange(6, 10))
            repository.setCustomIncrement(1_250_000)
            repository.setOneRepMaxFormula(OneRepMaxFormula.BRZYCKI)
            repository.setOnboardingCompleted(true)
            repository.setNotificationEnabled(NotificationKind.REST_TIMER, false)
            repository.setNotificationEnabled(NotificationKind.SESSION, true)
            repository.setNotificationPermissionRequested()

            repository.clear()

            assertEquals(UserPreferences(), repository.observe().first())
        }

    @Test
    fun `clear removes keys this build does not know about, not just the ones it does`() =
        withRawStore { repository, store ->
            store.edit { it[stringPreferencesKey("shoe_size")] = "44" }

            repository.clear()

            assertTrue(store.data.first().asMap().isEmpty())
        }

    @Test
    fun `a cleared store stays cleared across process death`() {
        withStore { repository ->
            repository.setTheme(ThemePreference.DARK)
            repository.clear()
        }

        withStore { repository -> assertEquals(UserPreferences(), repository.observe().first()) }
    }

    @Test
    fun `an enum name this build does not know falls back to the default`() =
        withRawStore { repository, store ->
            store.edit { it[stringPreferencesKey("unit_system")] = "NAUTICAL" }

            assertEquals(UnitSystem.METRIC, repository.observe().first().unitSystem)
        }

    @Test
    fun `a one-rep-max formula name this build does not know falls back to the default`() =
        withRawStore { repository, store ->
            store.edit { it[stringPreferencesKey("one_rep_max_formula")] = "LOMBARDI" }

            assertEquals(OneRepMaxFormula.EPLEY, repository.observe().first().oneRepMaxFormula)
        }

    @Test
    fun `a custom range with one end missing, or ends the wrong way round, falls back`() =
        withRawStore { repository, store ->
            store.edit { it[intPreferencesKey("custom_rep_range_min")] = 6 }
            assertEquals(RepRange.DEFAULT_CUSTOM, repository.observe().first().customRepRange)

            store.edit {
                it[intPreferencesKey("custom_rep_range_min")] = 12
                it[intPreferencesKey("custom_rep_range_max")] = 8
            }
            assertEquals(RepRange.DEFAULT_CUSTOM, repository.observe().first().customRepRange)
        }

    @Test
    fun `a stored custom increment of nothing reads as unset`() =
        withRawStore { repository, store ->
            store.edit { it[longPreferencesKey("custom_increment_milligrams")] = 0L }
            assertNull(repository.observe().first().customIncrement)
        }

    @Test
    fun `a custom increment of nothing is refused by the setter`() =
        withStore { repository ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setCustomIncrement(0) }
            }
        }

    @Test
    fun `a stored number the model refuses falls back to the default`() =
        withRawStore { repository, store ->
            store.edit {
                it[longPreferencesKey("default_rest_duration_seconds")] = 0
                it[longPreferencesKey("bar_weight_milligrams")] = -1
                it[intPreferencesKey("weekly_workout_goal")] = 9
            }

            val preferences = repository.observe().first()
            assertEquals(180.seconds, preferences.defaultRestDuration)
            assertEquals(20_000_000L, preferences.barWeight)
            assertEquals(UserPreferences().weeklyWorkoutGoal, preferences.weeklyWorkoutGoal)
        }

    @Test
    fun `the setters reject a value the model would refuse`() =
        withStore { repository ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setDefaultRestDuration(Duration.ZERO) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setDefaultRestDuration(Duration.INFINITE) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setBarWeight(0) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setWeeklyWorkoutGoal(0) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setDefaultRestDuration(500.milliseconds) }
            }

            assertEquals(UserPreferences(), repository.observe().first())
        }

    @Test
    fun `a stored rest, bar or step past its ceiling falls back to the default`() =
        withRawStore { repository, store ->
            store.edit {
                it[longPreferencesKey("default_rest_duration_seconds")] = 4_000_000_000_000_000
                it[longPreferencesKey("bar_weight_milligrams")] = Long.MAX_VALUE
                it[longPreferencesKey("custom_increment_milligrams")] = Long.MAX_VALUE
            }

            val preferences = repository.observe().first()
            assertEquals(UserPreferences.DEFAULT_REST_DURATION, preferences.defaultRestDuration)
            assertEquals(UserPreferences.DEFAULT_BAR_WEIGHT, preferences.barWeight)
            assertNull(preferences.customIncrement)
        }

    @Test
    fun `the setters reject a rest, bar or step past its ceiling, and take one at it`() =
        withStore { repository ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setDefaultRestDuration(UserPreferences.MAX_REST_DURATION + 1.seconds) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setBarWeight(UserPreferences.MAX_BAR_WEIGHT + 1) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setCustomIncrement(UserPreferences.MAX_CUSTOM_INCREMENT + 1) }
            }
            assertEquals(UserPreferences(), repository.observe().first())

            repository.setDefaultRestDuration(UserPreferences.MAX_REST_DURATION)
            repository.setBarWeight(UserPreferences.MAX_BAR_WEIGHT)
            repository.setCustomIncrement(UserPreferences.MAX_CUSTOM_INCREMENT)

            val preferences = repository.observe().first()
            assertEquals(UserPreferences.MAX_REST_DURATION, preferences.defaultRestDuration)
            assertEquals(UserPreferences.MAX_BAR_WEIGHT, preferences.barWeight)
            assertEquals(UserPreferences.MAX_CUSTOM_INCREMENT, preferences.customIncrement)
        }

    @Test
    fun `a rest duration finer than a second is stored to the second`() =
        withStore { repository ->
            repository.setDefaultRestDuration(90_500.milliseconds)

            assertEquals(90.seconds, repository.observe().first().defaultRestDuration)
        }

    @Test
    fun `a rack is stored as a line of text and read back whole`() =
        withRawStore { repository, store ->
            repository.setPlateInventory(HOME_RACK)

            assertEquals(
                "25000000x2;20000000x4;10000000x1",
                store.data.first()[stringPreferencesKey("plate_inventory_milligrams")],
            )
            assertEquals(HOME_RACK, repository.observe().first().plateInventory)
        }

    @Test
    fun `a rack with nothing on it is a different answer from never having been asked`() =
        withStore { repository ->
            repository.setPlateInventory(PlateInventory(emptyList()))

            val preferences = repository.observe().first()
            assertEquals(PlateInventory(emptyList()), preferences.plateInventory)
            assertEquals(PlateInventory(emptyList()), preferences.plates)
        }

    @Test
    fun `putting the rack back to null forgets it rather than freezing today's default`() =
        withRawStore { repository, store ->
            repository.setPlateInventory(HOME_RACK)

            repository.setPlateInventory(null)

            assertNull(store.data.first()[stringPreferencesKey("plate_inventory_milligrams")])
            assertEquals(
                PlateInventory.METRIC,
                repository.observe().first().plates,
            )
        }

    @Test
    fun `a rack survives process death`() {
        withStore { repository -> repository.setPlateInventory(HOME_RACK) }

        withStore { repository -> assertEquals(HOME_RACK, repository.observe().first().plateInventory) }
    }

    @Test
    fun `a size edited before anything is stored edits the standard rack`() =
        withStore { repository ->
            repository.setPlatePairs(weight = 20_000_000, pairs = 3)

            val rack = repository.observe().first().plates
            assertEquals(PlateInventory.METRIC.stock.map { it.weight }, rack.stock.map { it.weight })
            assertEquals(3, rack.stock.single { it.weight == 20_000_000L }.pairs)
        }

    @Test
    fun `a size the stored rack does not list is added to it`() =
        withStore { repository ->
            repository.setPlateInventory(HOME_RACK)

            repository.setPlatePairs(weight = 5_000_000, pairs = 2)

            assertEquals(
                listOf(25_000_000L, 20_000_000L, 10_000_000L, 5_000_000L),
                repository.observe().first().plateInventory?.stock?.map { it.weight },
            )
        }

    @Test
    fun `a weight or a count the model refuses is rejected rather than stored`() =
        withRawStore { repository, store ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setPlatePairs(weight = 1, pairs = 2) }
            }
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setPlatePairs(weight = 20_000_000, pairs = -1) }
            }

            assertNull(store.data.first()[stringPreferencesKey("plate_inventory_milligrams")])
        }

    @Test
    fun `concurrent edits to different sizes compose rather than clobbering`() =
        withStore { repository ->
            listOf(
                async(Dispatchers.IO) { repository.setPlatePairs(20_000_000, 1) },
                async(Dispatchers.IO) { repository.setPlatePairs(10_000_000, 2) },
                async(Dispatchers.IO) { repository.setPlatePairs(5_000_000, 3) },
                async(Dispatchers.IO) { repository.setPlatePairs(2_500_000, 4) },
            ).awaitAll()

            val rack = repository.observe().first().plates
            assertEquals(1, rack.stock.single { it.weight == 20_000_000L }.pairs)
            assertEquals(2, rack.stock.single { it.weight == 10_000_000L }.pairs)
            assertEquals(3, rack.stock.single { it.weight == 5_000_000L }.pairs)
            assertEquals(4, rack.stock.single { it.weight == 2_500_000L }.pairs)
        }

    @Test
    fun `a rack that cannot be read reads as never having been asked`() =
        withRawStore { repository, store ->
            listOf("not a rack", "25000000", "25000000x", "-1x2", "25000000xmany", "1x2").forEach { line ->
                store.edit { it[stringPreferencesKey("plate_inventory_milligrams")] = line }

                assertNull("\"$line\" should not have parsed", repository.observe().first().plateInventory)
            }
        }

    @Test
    fun `a rack stored out of order is repaired rather than discarded`() =
        withRawStore { repository, store ->
            store.edit { it[stringPreferencesKey("plate_inventory_milligrams")] = "10000000x1;25000000x2" }

            assertEquals(
                listOf(25_000_000L, 10_000_000L),
                repository.observe().first().plateInventory?.stock?.map { it.weight },
            )
        }

    @Test
    fun `a store that cannot be read at all emits the defaults instead of throwing`() =
        runTest {
            val repository = UserPreferencesRepositoryImpl(UnreadableDataStore)

            assertEquals(UserPreferences(), repository.observe().first())
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `a store that never becomes readable keeps retrying rather than ending the collection`() =
        runTest {
            val repository = UserPreferencesRepositoryImpl(UnreadableDataStore)
            val seen = mutableListOf<UserPreferences>()

            val collector = launch { repository.observe().toList(seen) }
            advanceTimeBy(RETRY_DELAY * RETRY_ROUNDS)
            val stillCollecting = collector.isActive
            collector.cancel()

            assertTrue("the collection ended on a read failure instead of retrying", stillCollecting)
            assertEquals(listOf(UserPreferences()), seen)
        }

    @Test
    @OptIn(ExperimentalCoroutinesApi::class)
    fun `a store that recovers publishes again, without the collector having resubscribed`() =
        runTest {
            val repository = UserPreferencesRepositoryImpl(FlakyDataStore(failures = 1))
            val seen = mutableListOf<UserPreferences>()

            val collector = launch { repository.observe().toList(seen) }
            advanceTimeBy(RETRY_DELAY * RETRY_ROUNDS)
            collector.cancel()

            assertEquals(
                listOf(UserPreferences(), UserPreferences(theme = ThemePreference.DARK)),
                seen,
            )
        }

    @Test
    fun `a store that fails for a reason other than IO still throws`() =
        runTest {
            val repository = UserPreferencesRepositoryImpl(BrokenDataStore)

            assertThrows(IllegalStateException::class.java) {
                runBlocking { repository.observe().first() }
            }
        }

    @Test
    fun `a fresh install carries the wireframe's own schedule`() =
        withStore { repository ->
            val reminders = repository.observe().first().reminders

            assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), reminders.days)
            assertEquals(LocalTime.of(18, 0), reminders.timeOfDay)
        }

    @Test
    fun `a day is added and removed without disturbing the others`() =
        withStore { repository ->
            repository.setReminderDay(DayOfWeek.SATURDAY, enabled = true)
            repository.setReminderDay(DayOfWeek.WEDNESDAY, enabled = false)

            assertEquals(
                setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY),
                repository.observe().first().reminders.days,
            )
        }

    @Test
    fun `clearing every day survives, rather than reading back as the default`() =
        withStore { repository ->
            DayOfWeek.entries.forEach { repository.setReminderDay(it, enabled = false) }

            assertEquals(emptySet<DayOfWeek>(), repository.observe().first().reminders.days)
        }

    @Test
    fun `the time round-trips to the minute`() =
        withStore { repository ->
            repository.setReminderTime(LocalTime.of(6, 45))

            assertEquals(LocalTime.of(6, 45), repository.observe().first().reminders.timeOfDay)
        }

    @Test
    fun `a time finer than a minute is refused rather than truncated`() =
        withStore { repository ->
            assertThrows(IllegalArgumentException::class.java) {
                runBlocking { repository.setReminderTime(LocalTime.of(18, 0, 30)) }
            }
        }

    @Test
    fun `a stored day line this build cannot read keeps whatever survived it`() =
        withRawStore { repository, store ->
            store.edit { it[stringPreferencesKey("reminder_days_iso")] = "1,banana,5,99" }

            assertEquals(
                setOf(DayOfWeek.MONDAY, DayOfWeek.FRIDAY),
                repository.observe().first().reminders.days,
            )
        }

    @Test
    fun `a stored time outside the day falls back to the default`() =
        withRawStore { repository, store ->
            store.edit { it[intPreferencesKey("reminder_time_minutes")] = 5_000 }

            assertEquals(LocalTime.of(18, 0), repository.observe().first().reminders.timeOfDay)
        }

    @Test
    fun `the two halves of the schedule degrade one at a time`() =
        withRawStore { repository, store ->
            store.edit { it[intPreferencesKey("reminder_time_minutes")] = 7 * 60 }

            val reminders = repository.observe().first().reminders

            assertEquals(LocalTime.of(7, 0), reminders.timeOfDay)
            assertEquals(setOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY), reminders.days)
        }

    @Test
    fun `a fresh install wants the rest timer and nothing else`() =
        withStore { repository ->
            val notifications = repository.observe().first().notifications

            assertEquals(setOf(NotificationKind.REST_TIMER), notifications.enabled)
            assertFalse(notifications.permissionRequested)
        }

    @Test
    fun `each notification kind is stored on its own`() =
        withStore { repository ->
            NotificationKind.entries.forEach { kind ->
                repository.setNotificationEnabled(kind, true)
                assertTrue("$kind should be on", kind in repository.observe().first().notifications)
            }

            repository.setNotificationEnabled(NotificationKind.SESSION, false)

            assertEquals(
                NotificationKind.entries.toSet() - NotificationKind.SESSION,
                repository.observe().first().notifications.enabled,
            )
        }

    @Test
    fun `turning the rest timer off is stored, rather than read back as its default`() =
        withStore { repository ->
            repository.setNotificationEnabled(NotificationKind.REST_TIMER, false)

            assertFalse(NotificationKind.REST_TIMER in repository.observe().first().notifications)
        }

    @Test
    fun `a notification flag this build cannot read falls back to that kind's own default`() =
        withRawStore { repository, store ->
            store.edit { it[stringPreferencesKey("notifications_reminders")] = "yes" }

            val notifications = repository.observe().first().notifications

            assertEquals(setOf(NotificationKind.REST_TIMER), notifications.enabled)
        }

    @Test
    fun `having asked for the permission is remembered, and cannot be un-asked`() =
        withRawStore { repository, store ->
            repository.setNotificationPermissionRequested()
            assertTrue(repository.observe().first().notifications.permissionRequested)

            store.edit { it[booleanPreferencesKey("notification_permission_requested")] = false }

            assertFalse(repository.observe().first().notifications.permissionRequested)
        }

    @Test
    fun `the notification settings survive process death`() {
        withStore { repository ->
            repository.setNotificationEnabled(NotificationKind.REMINDERS, true)
            repository.setNotificationEnabled(NotificationKind.REST_TIMER, false)
            repository.setNotificationPermissionRequested()
        }

        withStore { repository ->
            val notifications = repository.observe().first().notifications
            assertEquals(setOf(NotificationKind.REMINDERS), notifications.enabled)
            assertTrue(notifications.permissionRequested)
        }
    }

    /** [withRawStore] for the tests that have no reason to reach past the repository. */
    private fun withStore(block: suspend CoroutineScope.(UserPreferencesRepositoryImpl) -> Unit) =
        withRawStore { repository, _ -> block(repository) }

    /** Runs [block] against a repository over [storeFile] and the store behind it, then shuts the store down. */
    private fun withRawStore(
        block: suspend CoroutineScope.(UserPreferencesRepositoryImpl, DataStore<Preferences>) -> Unit,
    ) = runBlocking {
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        val store = PreferenceDataStoreFactory.create(scope = scope) { storeFile }
        try {
            withTimeout(TEST_TIMEOUT_MILLIS) {
                block(UserPreferencesRepositoryImpl(store), store)
            }
        } finally {
            scope.cancel()
            scope.coroutineContext.job.join()
        }
    }

    /** Waits until [seen] holds [count] emissions. */
    private suspend fun awaitEmissions(
        seen: List<*>,
        count: Int,
    ) {
        withTimeout(TEST_TIMEOUT_MILLIS) {
            while (seen.size < count) yield()
        }
    }

    /** Gives an emission that was going to arrive enough turns to have arrived. */
    private suspend fun quiesce() {
        repeat(YIELDS_PER_QUIESCE) { yield() }
    }

    private companion object {
        const val TEST_TIMEOUT_MILLIS = 10_000L
        const val YIELDS_PER_QUIESCE = 200

        /** `UserPreferencesRepositoryImpl.RETRY_DELAY`, which is private to it. */
        val RETRY_DELAY: Duration = 1.seconds

        /** Enough rounds that "it retried" cannot be one retry that happened to be in flight. */
        const val RETRY_ROUNDS = 5

        /** Three plate sizes with uneven counts, in kilos. */
        val HOME_RACK = PlateInventory(
            listOf(
                PlateStock(weight = 25_000_000, pairs = 2),
                PlateStock(weight = 20_000_000, pairs = 4),
                PlateStock(weight = 10_000_000, pairs = 1),
            ),
        )
    }
}

/** A store whose file cannot be read — the case `observe`'s `retryWhen` exists for. */
private object UnreadableDataStore : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow { throw IOException("the file is not readable") }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        throw IOException("the file is not readable")
}

/** A store that fails [failures] reads and then works. */
private class FlakyDataStore(private var failures: Int) : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow {
        if (failures > 0) {
            failures--
            throw IOException("the file is not readable yet")
        }
        emit(preferencesOf(stringPreferencesKey("theme") to ThemePreference.DARK.name))
        awaitCancellation()
    }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        throw UnsupportedOperationException("reads only")
}

/** A store failing. */
private object BrokenDataStore : DataStore<Preferences> {
    override val data: Flow<Preferences> = flow { error("not an IO problem") }

    override suspend fun updateData(transform: suspend (Preferences) -> Preferences): Preferences =
        error("not an IO problem")
}
