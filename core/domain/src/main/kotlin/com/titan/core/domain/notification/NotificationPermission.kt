package com.titan.core.domain.notification

/** Whether the system will carry anything this app posts. */
interface NotificationPermission {

    /** Whether a notification posted right now would be delivered. */
    fun areNotificationsAllowed(): Boolean

    /** Whether this device has a runtime permission to ask for at all — Android 13 and up. */
    val isRuntimePermissionRequired: Boolean
}

/** The three positions a user can be in, as far as a notification-backed setting is concerned. */
enum class NotificationPermissionState {

    /** Notifications get through. */
    GRANTED,

    /** Android 13+, never prompted. */
    NOT_REQUESTED,

    /** Refused, or switched off in system settings. */
    DENIED,
    ;

    /** Whether anything posted now would actually arrive. */
    val isGranted: Boolean get() = this == GRANTED

    companion object {

        /**
         * @param allowed [NotificationPermission.areNotificationsAllowed], read just now.
         * @param runtimePermissionRequired [NotificationPermission.isRuntimePermissionRequired].
         * @param alreadyRequested [NotificationPreferences.permissionRequested].
         */
        fun of(
            allowed: Boolean,
            runtimePermissionRequired: Boolean,
            alreadyRequested: Boolean,
        ): NotificationPermissionState =
            when {
                allowed -> GRANTED
                runtimePermissionRequired && !alreadyRequested -> NOT_REQUESTED
                else -> DENIED
            }
    }
}
