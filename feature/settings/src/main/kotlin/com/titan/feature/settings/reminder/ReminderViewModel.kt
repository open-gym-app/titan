package com.titan.feature.settings.reminder

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.notification.NotificationKind
import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.notification.ReminderScheduler
import com.titan.core.domain.repository.UserPreferencesRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.RequestNotificationPermissionUseCase
import com.titan.core.ui.state.savedScreenState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import java.time.DayOfWeek
import java.time.LocalTime
import java.time.ZoneId
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds

/** The reminder screen's state, the writes behind it, and the alarms behind those. */
@HiltViewModel
class ReminderViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val reminderScheduler: ReminderScheduler,
    private val notificationPermission: NotificationPermission,
    private val requestNotificationPermission: RequestNotificationPermissionUseCase,
    private val clock: Clock,
) : ViewModel() {

    private val screenState = savedStateHandle.savedScreenState(viewModelScope) {
        ScreenState(
            notificationsAllowed = notificationPermission.areNotificationsAllowed(),
            isExact = reminderScheduler.isExact(),
        )
    }

    val uiState: StateFlow<ReminderUiState> = combine(
        userPreferencesRepository.observe(),
        screenState,
    ) { preferences, screen ->
        val enabled = NotificationKind.REMINDERS in preferences.notifications
        ReminderUiState(
            enabled = enabled,
            reminders = preferences.reminders,
            nextOccurrence = when {
                enabled -> preferences.reminders.nextOccurrenceOrNull(clock.nowMillis(), ZoneId.systemDefault())
                else -> null
            },
            permission = NotificationPermissionState.of(
                allowed = screen.notificationsAllowed,
                runtimePermissionRequired = notificationPermission.isRuntimePermissionRequired,
                alreadyRequested = preferences.notifications.permissionRequested,
            ),
            isExact = screen.isExact,
            permissionRequest = screen.permissionRequest,
            timePickerOpen = screen.timePickerOpen,
            saveFailed = screen.saveFailed,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(SUBSCRIPTION_TIMEOUT_MS),
        initialValue = ReminderUiState(timePickerOpen = screenState.value.timePickerOpen),
    )

    fun onEvent(event: ReminderEvent) {
        when (event) {
            is ReminderEvent.Toggled -> setEnabled(event.enabled)
            is ReminderEvent.DaySelected -> setDay(event.day, event.selected)
            ReminderEvent.TimeRequested -> screenState.update { it.copy(timePickerOpen = true) }
            ReminderEvent.TimeDismissed -> screenState.update { it.copy(timePickerOpen = false) }
            is ReminderEvent.TimeSelected -> setTime(event.time)
            ReminderEvent.PermissionRequested -> write { maybePrompt() }
            ReminderEvent.PermissionRequestShown -> screenState.update { it.copy(permissionRequest = false) }
            ReminderEvent.PermissionRechecked -> recheck()
            ReminderEvent.MessageShown -> screenState.update { it.copy(saveFailed = false) }
        }
    }

    /** Stores the switch, and asks for the permission behind it if this is it going on. */
    private fun setEnabled(enabled: Boolean) =
        write {
            userPreferencesRepository.setNotificationEnabled(NotificationKind.REMINDERS, enabled)
            if (enabled) maybePrompt()
        }

    /** Stores one day's cell. */
    private fun setDay(
        day: DayOfWeek,
        selected: Boolean,
    ) = write { userPreferencesRepository.setReminderDay(day, selected) }

    /** Stores the chosen time, with the clock face closed first. */
    private fun setTime(time: LocalTime) {
        screenState.update { it.copy(timePickerOpen = false) }
        write { userPreferencesRepository.setReminderTime(time) }
    }

    /** Asks the screen to raise the system permission prompt, where Android will show it. */
    private suspend fun maybePrompt() {
        if (requestNotificationPermission()) {
            screenState.update { it.copy(permissionRequest = true) }
        }
    }

    /** Re-reads both of the answers only the system has. */
    private fun recheck() =
        screenState.update {
            it.copy(
                notificationsAllowed = notificationPermission.areNotificationsAllowed(),
                isExact = reminderScheduler.isExact(),
            )
        }

    /** Runs a settings write and re-arms the alarms from what it stored. Cancellation is re-thrown. */
    private fun write(block: suspend () -> Unit) {
        viewModelScope.launch {
            try {
                block()
                reminderScheduler.sync()
            } catch (cancellation: CancellationException) {
                throw cancellation
            } catch (_: Throwable) {
                screenState.update { it.copy(saveFailed = true) }
            }
        }
    }

    /** What the screen shows and what the store does not know about. */
    @Serializable
    private data class ScreenState(
        @Transient
        val notificationsAllowed: Boolean = false,
        @Transient
        val isExact: Boolean = true,
        @Transient
        val permissionRequest: Boolean = false,
        val timePickerOpen: Boolean = false,
        @Transient
        val saveFailed: Boolean = false,
    )

    private companion object {
        val SUBSCRIPTION_TIMEOUT_MS = 5.seconds.inWholeMilliseconds
    }
}
