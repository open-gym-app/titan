package com.titan.core.domain.usecase

import com.titan.core.domain.notification.NotificationPermission
import com.titan.core.domain.notification.NotificationPermissionState
import com.titan.core.domain.repository.UserPreferencesRepository
import kotlinx.coroutines.flow.first

/** The decision to raise the system's notification permission prompt, taken once and in one place. */
class RequestNotificationPermissionUseCase(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val permission: NotificationPermission,
) {

    /** @return whether the caller should raise the system prompt now. */
    suspend operator fun invoke(): Boolean {
        val alreadyRequested = userPreferencesRepository.observe().first().notifications.permissionRequested
        val state = NotificationPermissionState.of(
            allowed = permission.areNotificationsAllowed(),
            runtimePermissionRequired = permission.isRuntimePermissionRequired,
            alreadyRequested = alreadyRequested,
        )
        if (state != NotificationPermissionState.NOT_REQUESTED) return false

        userPreferencesRepository.setNotificationPermissionRequested()
        return true
    }
}
