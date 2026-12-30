package com.titan.feature.settings

import androidx.lifecycle.SavedStateHandle
import com.titan.core.domain.fake.FakeHealthConnect
import com.titan.core.domain.fake.FakeNotificationPermission
import com.titan.core.domain.fake.FakeTemplateRepository
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.RepRange
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.TrainingGoal
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.NotificationPreferences
import com.titan.core.domain.usecase.CreateTemplateUseCase
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import com.titan.core.domain.usecase.RestoreDefaultTemplatesUseCase
import com.titan.core.testing.MainDispatcherRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException
import kotlin.time.Duration.Companion.seconds

/** The settings ViewModel against in-memory stores. */
@OptIn(ExperimentalCoroutinesApi::class)
class SettingsViewModelTest {

    private val preferences = FakeUserPreferencesRepository()
    private val localData = FakeLocalDataRepository()
    private val notificationPermission = FakeNotificationPermission(allowed = false)
    private val healthConnect = FakeHealthConnect(granted = emptySet())
    private val templates = templatesNamed("Push", "Legs", "Arms")
    private val defaults = FakeDefaultTemplateCatalogue("Push", "Legs", "Arms")

    @get:Rule
    val mainDispatcher = MainDispatcherRule()

    @Test
    fun `the state is what the stores say`() =
        runTest {
            val viewModel = viewModel(
                preferences = FakeUserPreferencesRepository(
                    UserPreferences(theme = ThemePreference.DARK, barWeight = 15_000_000),
                ),
                localData = FakeLocalDataRepository(DataFootprint(sessions = 12, sets = 140)),
            )
            collectState(viewModel)

            val state = viewModel.uiState.value
            assertEquals(ThemePreference.DARK, state.preferences.theme)
            assertEquals(15_000_000L, state.preferences.barWeight)
            assertEquals(DataFootprint(sessions = 12, sets = 140), state.footprint)
        }

    @Test
    fun `a row's event opens its dialog, and dismissing closes it`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.DialogRequested(SettingsDialog.THEME))
            assertEquals(SettingsDialog.THEME, viewModel.uiState.value.dialog)

            viewModel.onEvent(SettingsEvent.DialogDismissed)
            assertNull(viewModel.uiState.value.dialog)
        }

    @Test
    fun `every setting is written through, and the state follows the store`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.ThemeSelected(ThemePreference.LIGHT))
            viewModel.onEvent(SettingsEvent.UnitSystemSelected(UnitSystem.IMPERIAL))
            viewModel.onEvent(SettingsEvent.RestDurationSelected(240.seconds))
            viewModel.onEvent(SettingsEvent.BarWeightSelected(15_000_000))
            viewModel.onEvent(SettingsEvent.TrainingGoalSelected(TrainingGoal.HYPERTROPHY))
            viewModel.onEvent(SettingsEvent.FitnessLevelSelected(FitnessLevel.ADVANCED))
            viewModel.onEvent(SettingsEvent.OneRepMaxFormulaSelected(OneRepMaxFormula.BRZYCKI))
            viewModel.onEvent(SettingsEvent.WarmupSuggestionsToggled(false))
            viewModel.onEvent(SettingsEvent.AutoOpenRestTimerToggled(false))
            viewModel.onEvent(SettingsEvent.WeeklyGoalSelected(3))

            assertEquals(
                UserPreferences(
                    theme = ThemePreference.LIGHT,
                    unitSystem = UnitSystem.IMPERIAL,
                    defaultRestDuration = 240.seconds,
                    barWeight = 15_000_000,
                    trainingGoal = TrainingGoal.HYPERTROPHY,
                    fitnessLevel = FitnessLevel.ADVANCED,
                    oneRepMaxFormula = OneRepMaxFormula.BRZYCKI,
                    warmupSuggestions = false,
                    autoOpenRestTimer = false,
                    weeklyWorkoutGoal = 3,
                ),
                viewModel.uiState.value.preferences,
            )
        }

    @Test
    fun `the warm-up switch goes back on without a dialog in the way`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.WarmupSuggestionsToggled(false))
            viewModel.onEvent(SettingsEvent.WarmupSuggestionsToggled(true))

            assertTrue(viewModel.uiState.value.preferences.warmupSuggestions)
            assertNull(viewModel.uiState.value.dialog)
        }

    @Test
    fun `a CUSTOM goal writes its range and step beside it`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(
                SettingsEvent.TrainingGoalSelected(
                    TrainingGoal.CUSTOM,
                    customRepRange = RepRange(6, 10),
                    customIncrement = 1_250_000,
                ),
            )

            val preferences = viewModel.uiState.value.preferences
            assertEquals(TrainingGoal.CUSTOM, preferences.trainingGoal)
            assertEquals(RepRange(6, 10), preferences.customRepRange)
            assertEquals(1_250_000L, preferences.customIncrement)
        }

    @Test
    fun `the CUSTOM goal, its range and its step are stored in one write`() =
        runTest {
            val writes = mutableListOf<String>()
            preferences.beforeWrite = { writes += it }
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(
                SettingsEvent.TrainingGoalSelected(TrainingGoal.CUSTOM, RepRange(6, 10), 1_250_000),
            )

            assertEquals(listOf("setTrainingGoal"), writes)
        }

    @Test
    fun `a named goal leaves the CUSTOM range and step as they were`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            viewModel.onEvent(
                SettingsEvent.TrainingGoalSelected(TrainingGoal.CUSTOM, RepRange(6, 10), 1_250_000),
            )

            viewModel.onEvent(SettingsEvent.TrainingGoalSelected(TrainingGoal.STRENGTH))

            val preferences = viewModel.uiState.value.preferences
            assertEquals(TrainingGoal.STRENGTH, preferences.trainingGoal)
            assertEquals(RepRange(6, 10), preferences.customRepRange)
            assertEquals(1_250_000L, preferences.customIncrement)
        }

    @Test
    fun `choosing a value closes the picker`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.DialogRequested(SettingsDialog.THEME))
            viewModel.onEvent(SettingsEvent.ThemeSelected(ThemePreference.LIGHT))

            assertNull(viewModel.uiState.value.dialog)
        }

    @Test
    fun `a write that fails is reported instead of being swallowed`() =
        runTest {
            preferences.writeFailure = IOException("no space left on device")
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.ThemeSelected(ThemePreference.LIGHT))

            assertEquals(SettingsMessage.SaveFailed, viewModel.uiState.value.message)
            assertEquals(ThemePreference.SYSTEM, viewModel.uiState.value.preferences.theme)
        }

    @Test
    fun `a value the store refuses is reported, not thrown at the user`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.BarWeightSelected(0))

            assertEquals(SettingsMessage.SaveFailed, viewModel.uiState.value.message)
            assertEquals(UserPreferences().barWeight, viewModel.uiState.value.preferences.barWeight)
        }

    @Test
    fun `a message is shown once and then dropped`() =
        runTest {
            preferences.writeFailure = IOException("no space left on device")
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.ThemeSelected(ThemePreference.LIGHT))
            viewModel.onEvent(SettingsEvent.MessageShown)

            assertNull(viewModel.uiState.value.message)
        }

    @Test
    fun `the state names the defaults the user has deleted, and follows the template list`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            assertEquals(emptyList<String>(), viewModel.uiState.value.missingDefaultTemplates)

            templates.delete(2L)

            assertEquals(listOf("Legs"), viewModel.uiState.value.missingDefaultTemplates)
        }

    @Test
    fun `confirming the restore adds the missing defaults, closes the dialog and reports the count`() =
        runTest {
            val templates = templatesNamed("Push")
            val viewModel = viewModel(templates = templates)
            collectState(viewModel)
            viewModel.onEvent(SettingsEvent.DialogRequested(SettingsDialog.RESTORE_TEMPLATES))

            viewModel.onEvent(SettingsEvent.RestoreDefaultTemplatesConfirmed)

            val state = viewModel.uiState.value
            assertEquals(listOf("Push", "Legs", "Arms"), templates.all.map(WorkoutTemplate::name))
            assertNull(state.dialog)
            assertEquals(SettingsMessage.TemplatesRestored(2), state.message)
            assertEquals(emptyList<String>(), state.missingDefaultTemplates)
        }

    @Test
    fun `an unreadable catalogue leaves the screen working, with nothing to restore`() =
        runTest {
            defaults.readFailure = IOException("database is locked")
            val viewModel = viewModel(
                preferences = FakeUserPreferencesRepository(UserPreferences(theme = ThemePreference.DARK)),
            )
            collectState(viewModel)

            assertEquals(ThemePreference.DARK, viewModel.uiState.value.preferences.theme)
            assertEquals(emptyList<String>(), viewModel.uiState.value.missingDefaultTemplates)
        }

    @Test
    fun `a restore that cannot write says so`() =
        runTest {
            val templates = FakeTemplateRepository()
            templates.writeFailure = IOException("disk full")
            val viewModel = viewModel(templates = templates)
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.RestoreDefaultTemplatesConfirmed)

            assertEquals(SettingsMessage.RestoreFailed, viewModel.uiState.value.message)
        }

    @Test
    fun `confirming the deletion wipes everything and says so`() =
        runTest {
            val viewModel = viewModel(
                localData = FakeLocalDataRepository(DataFootprint(sessions = 12, sets = 140)),
            )
            collectState(viewModel)
            viewModel.onEvent(SettingsEvent.DialogRequested(SettingsDialog.DELETE_ALL))

            viewModel.onEvent(SettingsEvent.DeleteAllConfirmed)

            val state = viewModel.uiState.value
            assertEquals(DataFootprint(), state.footprint)
            assertEquals(SettingsMessage.DeleteSucceeded, state.message)
            assertNull(state.dialog)
            assertEquals(false, state.isDeleting)
        }

    @Test
    fun `a wipe that fails says so rather than reporting success`() =
        runTest {
            val failing = FakeLocalDataRepository(DataFootprint(sessions = 12))
            failing.deleteFailure = IllegalStateException("the database is locked")
            val viewModel = viewModel(localData = failing)
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.DeleteAllConfirmed)

            assertEquals(SettingsMessage.DeleteFailed, viewModel.uiState.value.message)
            assertEquals(false, viewModel.uiState.value.isDeleting)
        }

    @Test
    fun `a second confirmation while a wipe is running is ignored`() =
        runTest {
            Dispatchers.setMain(StandardTestDispatcher(testScheduler))
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.DeleteAllConfirmed)
            viewModel.onEvent(SettingsEvent.DeleteAllConfirmed)

            advanceUntilIdle()

            assertEquals(1, localData.deleteCount)
            assertEquals(false, viewModel.uiState.value.isDeleting)
        }

    @Test
    fun `enabling nothing asks for nothing`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.ThemeSelected(ThemePreference.DARK))
            viewModel.onEvent(SettingsEvent.UnitSystemSelected(UnitSystem.IMPERIAL))
            viewModel.onEvent(SettingsEvent.DialogRequested(SettingsDialog.DELETE_ALL))

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
            assertFalse(preferences.observe().first().notifications.permissionRequested)
        }

    @Test
    fun `turning a notification off asks for nothing either`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.REST_TIMER, false))

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
            assertFalse(preferences.observe().first().notifications.permissionRequested)
        }

    @Test
    fun `turning the first notification on is what raises the prompt`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.REMINDERS, true))

            val state = viewModel.uiState.value
            assertTrue(state.notificationPermissionRequest)
            assertTrue(NotificationKind.REMINDERS in state.preferences.notifications)
        }

    @Test
    fun `the prompt goes up once, however many switches are turned on`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.REMINDERS, true))
            viewModel.onEvent(SettingsEvent.Notification.PermissionRequestShown)
            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.SESSION, true))

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
            assertEquals(NotificationPermissionState.DENIED, viewModel.uiState.value.notificationPermission)
        }

    @Test
    fun `a permission that is already granted is not asked for`() =
        runTest {
            val viewModel = viewModel(notificationPermission = FakeNotificationPermission(allowed = true))
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.PROGRESSION, true))

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
            assertEquals(NotificationPermissionState.GRANTED, viewModel.uiState.value.notificationPermission)
        }

    @Test
    fun `there is nothing to prompt for below Android 13, so the state is denied outright`() =
        runTest {
            val viewModel = viewModel(
                notificationPermission = FakeNotificationPermission(
                    allowed = false,
                    runtimePermissionRequired = false,
                ),
            )
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.REMINDERS, true))

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
            assertEquals(NotificationPermissionState.DENIED, viewModel.uiState.value.notificationPermission)
        }

    @Test
    fun `the state follows the system when the screen comes back`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.REMINDERS, true))
            viewModel.onEvent(SettingsEvent.Notification.PermissionRequestShown)

            notificationPermission.allowed = true
            viewModel.onEvent(SettingsEvent.Notification.PermissionRechecked)

            assertEquals(NotificationPermissionState.GRANTED, viewModel.uiState.value.notificationPermission)
        }

    @Test
    fun `the row that offers the prompt raises it without a switch being touched`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            assertEquals(NotificationPermissionState.NOT_REQUESTED, viewModel.uiState.value.notificationPermission)

            viewModel.onEvent(SettingsEvent.Notification.PermissionRequested)

            assertTrue(viewModel.uiState.value.notificationPermissionRequest)
        }

    @Test
    fun `the request is cleared once the screen has raised it`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)
            viewModel.onEvent(SettingsEvent.Notification.PermissionRequested)

            viewModel.onEvent(SettingsEvent.Notification.PermissionRequestShown)

            assertFalse(viewModel.uiState.value.notificationPermissionRequest)
        }

    @Test
    fun `a notification write that fails says so`() =
        runTest {
            val failing = FakeUserPreferencesRepository()
            failing.writeFailure = IOException("no space left on device")
            val viewModel = viewModel(preferences = failing)
            collectState(viewModel)

            viewModel.onEvent(SettingsEvent.Notification.Toggled(NotificationKind.REMINDERS, true))

            assertEquals(SettingsMessage.SaveFailed, viewModel.uiState.value.message)
        }

    @Test
    fun `a store that already knows the answer renders the switches from it`() =
        runTest {
            val viewModel = viewModel(
                preferences = FakeUserPreferencesRepository(
                    UserPreferences(
                        notifications = NotificationPreferences(
                            enabled = setOf(NotificationKind.SESSION),
                            permissionRequested = true,
                        ),
                    ),
                ),
            )
            collectState(viewModel)

            val notifications = viewModel.uiState.value.preferences.notifications
            assertEquals(setOf(NotificationKind.SESSION), notifications.enabled)
            assertEquals(NotificationPermissionState.DENIED, viewModel.uiState.value.notificationPermission)
        }

    @Test
    fun `an open dialog comes back after process death`() =
        runTest {
            val handle = SavedStateHandle()
            val before = viewModel(savedState = handle)
            collectState(before)
            before.onEvent(SettingsEvent.DialogRequested(SettingsDialog.REST_DURATION))

            val restored = viewModel(savedState = handle.afterProcessDeath())
            collectState(restored)

            assertEquals(SettingsDialog.REST_DURATION, restored.uiState.value.dialog)
        }

    @Test
    fun `the Health Connect row is offered where Health Connect is available`() =
        runTest {
            val viewModel = viewModel()
            collectState(viewModel)

            assertTrue(viewModel.uiState.value.healthConnectOffered)
        }

    @Test
    fun `the Health Connect row is offered where it is only missing, so it can be installed`() =
        runTest {
            healthConnect.availability = HealthConnectAvailability.NOT_INSTALLED
            val viewModel = viewModel()
            collectState(viewModel)

            assertTrue(viewModel.uiState.value.healthConnectOffered)
        }

    @Test
    fun `the Health Connect row is withheld where it can never run, and offered once it can`() =
        runTest {
            healthConnect.availability = HealthConnectAvailability.UNSUPPORTED
            val viewModel = viewModel()
            collectState(viewModel)

            assertFalse(viewModel.uiState.value.healthConnectOffered)

            healthConnect.availability = HealthConnectAvailability.AVAILABLE
            viewModel.onEvent(SettingsEvent.HealthConnectRechecked)

            assertTrue(viewModel.uiState.value.healthConnectOffered)
        }

    private fun templatesNamed(vararg names: String) =
        FakeTemplateRepository(names.mapIndexed { index, name -> WorkoutTemplate(id = index + 1L, name = name) })

    private fun viewModel(
        preferences: FakeUserPreferencesRepository = this.preferences,
        localData: FakeLocalDataRepository = this.localData,
        notificationPermission: FakeNotificationPermission = this.notificationPermission,
        templates: FakeTemplateRepository = this.templates,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = SettingsViewModel(
        savedState,
        preferences,
        localData,
        notificationPermission,
        RequestNotificationPermissionUseCase(preferences, notificationPermission),
        RestoreDefaultTemplatesUseCase(defaults, templates, CreateTemplateUseCase(templates)),
        healthConnect,
    )

    /** `WhileSubscribed` needs a subscriber, or the state never leaves its initial value. */
    private fun TestScope.collectState(viewModel: SettingsViewModel) {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect { }
        }
    }
}
