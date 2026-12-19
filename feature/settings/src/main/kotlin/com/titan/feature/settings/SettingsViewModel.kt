package com.titan.feature.settings

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.healthconnect.HealthConnect
import com.titan.core.domain.healthconnect.HealthConnectAvailability
import com.titan.core.domain.healthconnect.availabilityOrUnsupported
import com.titan.core.domain.model.DefaultTemplateName
import com.titan.core.domain.model.FitnessLevel
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.ThemePreference
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.repository.LocalDataRepository
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import com.titan.core.domain.usecase.RestoreDefaultTemplatesUseCase
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The settings screen's state, and the writes behind it. Cancellation is re-thrown in both, as it must be: a cancelled
 * `viewModelScope` is the screen going away, not a write that failed.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val localDataRepository: LocalDataRepository,
    private val notificationPermission: NotificationPermission,
    private val requestNotificationPermission: RequestNotificationPermissionUseCase,
    private val restoreDefaultTemplates: RestoreDefaultTemplatesUseCase,
    private val healthConnect: HealthConnect,
) : ViewModel() {

    /** What the screen owns. */
    private val screenState = savedStateHandle.savedScreenState(viewModelScope) {
        ScreenState(
            notificationsAllowed = notificationPermission.areNotificationsAllowed(),
            healthConnectOffered = healthConnect.isOffered(),
        )
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.observe(),
        localDataRepository.observeFootprint(),
        restoreDefaultTemplates.observeMissing().catch { emit(emptyList()) },
        screenState,
    ) { preferences, footprint, missingTemplates, screen ->
        SettingsUiState(
            preferences = preferences,
            footprint = footprint,
            dialog = screen.dialog,
            isDeleting = screen.isDeleting,
            message = screen.message,
            missingDefaultTemplates = missingTemplates.map(DefaultTemplateName::current),
            notificationPermission = NotificationPermissionState.of(
                allowed = screen.notificationsAllowed,
                runtimePermissionRequired = notificationPermission.isRuntimePermissionRequired,
                alreadyRequested = preferences.notifications.permissionRequested,
            ),
            notificationPermissionRequest = screen.notificationPermissionRequest,
            healthConnectOffered = screen.healthConnectOffered,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = SettingsUiState(dialog = screenState.value.dialog),
    )

    fun onEvent(event: SettingsEvent) {
        when (event) {
            is SettingsEvent.DialogRequested -> screenState.update { it.copy(dialog = event.dialog) }

            SettingsEvent.DialogDismissed -> dismissDialog()

            is SettingsEvent.ThemeSelected -> setTheme(event.theme)

            is SettingsEvent.UnitSystemSelected -> setUnitSystem(event.unitSystem)

            is SettingsEvent.RestDurationSelected -> setRestDuration(event.duration)

            is SettingsEvent.BarWeightSelected -> setBarWeight(event.milligrams)

            is SettingsEvent.TrainingGoalSelected -> setTrainingGoal(event)

            is SettingsEvent.FitnessLevelSelected -> setFitnessLevel(event.level)

            is SettingsEvent.OneRepMaxFormulaSelected -> setOneRepMaxFormula(event.formula)

            is SettingsEvent.WeeklyGoalSelected -> setWeeklyGoal(event.goal)

            is SettingsEvent.WarmupSuggestionsToggled -> setWarmupSuggestions(event.enabled)

            is SettingsEvent.AutoOpenRestTimerToggled -> setAutoOpenRestTimer(event.enabled)

            is SettingsEvent.Notification -> onNotificationEvent(event)

            SettingsEvent.RestoreDefaultTemplatesConfirmed -> restoreMissingTemplates()

            SettingsEvent.DeleteAllConfirmed -> deleteAll()

            SettingsEvent.HealthConnectRechecked ->
                screenState.update { it.copy(healthConnectOffered = healthConnect.isOffered()) }

            SettingsEvent.MessageShown -> screenState.update { it.copy(message = null) }
        }
    }

    /** The notifications group, handled as the one conversation it is. */
    private fun onNotificationEvent(event: SettingsEvent.Notification) {
        when (event) {
            is SettingsEvent.Notification.Toggled -> setNotificationEnabled(event.kind, event.enabled)

            SettingsEvent.Notification.PermissionRequested -> write { maybeRequestNotificationPermission() }

            SettingsEvent.Notification.PermissionRequestShown ->
                screenState.update { it.copy(notificationPermissionRequest = false) }

            SettingsEvent.Notification.PermissionRechecked -> recheckNotificationPermission()
        }
    }

    private fun setTheme(theme: ThemePreference) = writeAndDismiss { userPreferencesRepository.setTheme(theme) }

    private fun setUnitSystem(unitSystem: UnitSystem) =
        writeAndDismiss { userPreferencesRepository.setUnitSystem(unitSystem) }

    private fun setRestDuration(duration: Duration) =
        writeAndDismiss { userPreferencesRepository.setDefaultRestDuration(duration) }

    private fun setBarWeight(milligrams: Long) = writeAndDismiss { userPreferencesRepository.setBarWeight(milligrams) }

    /** The goal, then whatever CUSTOM asked for. */
    private fun setTrainingGoal(event: SettingsEvent.TrainingGoalSelected) =
        writeAndDismiss {
            userPreferencesRepository.setTrainingGoal(event.goal)
            event.customRepRange?.let { userPreferencesRepository.setCustomRepRange(it) }
            event.customIncrement?.let { userPreferencesRepository.setCustomIncrement(it) }
        }

    private fun setFitnessLevel(level: FitnessLevel) =
        writeAndDismiss { userPreferencesRepository.setFitnessLevel(level) }

    private fun setOneRepMaxFormula(formula: OneRepMaxFormula) =
        writeAndDismiss { userPreferencesRepository.setOneRepMaxFormula(formula) }

    private fun setWeeklyGoal(goal: Int) = writeAndDismiss { userPreferencesRepository.setWeeklyWorkoutGoal(goal) }

    private fun setWarmupSuggestions(enabled: Boolean) =
        write { userPreferencesRepository.setWarmupSuggestions(enabled) }

    private fun setAutoOpenRestTimer(enabled: Boolean) =
        write { userPreferencesRepository.setAutoOpenRestTimer(enabled) }

    /** Stores a notification switch, and asks for the permission behind it if this is the first one to go on. */
    private fun setNotificationEnabled(
        kind: NotificationKind,
        enabled: Boolean,
    ) = write {
        userPreferencesRepository.setNotificationEnabled(kind, enabled)
        if (enabled) maybeRequestNotificationPermission()
    }

    /** Asks the screen to raise the system permission prompt, where Android will show it. */
    private suspend fun maybeRequestNotificationPermission() {
        if (screenState.value.notificationPermissionRequest) return

        val allowed = notificationPermission.areNotificationsAllowed()
        screenState.update { it.copy(notificationsAllowed = allowed) }

        if (requestNotificationPermission()) {
            screenState.update { it.copy(notificationPermissionRequest = true) }
        }
    }

    /** Re-reads the system's answer. */
    private fun recheckNotificationPermission() =
        screenState.update { it.copy(notificationsAllowed = notificationPermission.areNotificationsAllowed()) }

    /** Closes the picker, then stores the choice. */
    private fun writeAndDismiss(block: suspend () -> Unit) {
        dismissDialog()
        write(block)
    }

    /** Runs a settings write, turning any refusal into a sentence. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update { it.copy(message = SettingsMessage.SaveFailed) }
            }
        }
    }

    private fun dismissDialog() = screenState.update { it.copy(dialog = null) }

    /** The restore in flight, if any. */
    private var restoreJob: Job? = null

    /** Puts back the deleted default templates and says how many came back. */
    private fun restoreMissingTemplates() {
        dismissDialog()
        if (restoreJob?.isActive == true) return
        restoreJob = viewModelScope.launch {
            val message = try {
                restoreDefaultTemplates().fold(
                    onSuccess = { SettingsMessage.TemplatesRestored(it) },
                    onFailure = { SettingsMessage.RestoreFailed },
                )
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                SettingsMessage.RestoreFailed
            }
            screenState.update { it.copy(message = message) }
        }
    }

    /** Erases everything, with the dialog left up and inert until it is over. */
    private fun deleteAll() {
        if (screenState.value.isDeleting) return
        screenState.update { it.copy(isDeleting = true) }

        viewModelScope.launch {
            val message = try {
                localDataRepository.deleteAll()
                SettingsMessage.DeleteSucceeded
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                SettingsMessage.DeleteFailed
            }
            screenState.update { it.copy(isDeleting = false, dialog = null, message = message) }
        }
    }

    /** What the screen shows and what the stores do not know about. */
    @Serializable
    private data class ScreenState(
        val dialog: SettingsDialog? = null,
        @Transient
        val isDeleting: Boolean = false,
        @Transient
        val message: SettingsMessage? = null,
        val notificationsAllowed: Boolean = false,
        @Transient
        val notificationPermissionRequest: Boolean = false,
        val healthConnectOffered: Boolean = false,
    )

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}

/**
 * Whether the Health Connect row is drawn: wherever Health Connect can be used, or can be once it is installed or
 * updated.
 */
private fun HealthConnect.isOffered(): Boolean = availabilityOrUnsupported() != HealthConnectAvailability.UNSUPPORTED
