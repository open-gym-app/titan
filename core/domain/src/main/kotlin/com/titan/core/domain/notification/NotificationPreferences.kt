package com.titan.core.domain.notification

/**
 * Which kinds of notification the user has agreed to, and whether they have ever been asked for the permission behind
 * them.
 *
 * @param enabled the kinds the user wants.
 * @param permissionRequested whether the system permission prompt has already been shown once.
 */
data class NotificationPreferences(
    val enabled: Set<NotificationKind> = DEFAULT_ENABLED,
    val permissionRequested: Boolean = false,
) {

    /** Whether the user wants to hear about [kind]. */
    operator fun contains(kind: NotificationKind): Boolean = kind in enabled

    /** This, with [kind] turned on or off. */
    fun with(
        kind: NotificationKind,
        enabled: Boolean,
    ): NotificationPreferences = copy(enabled = if (enabled) this.enabled + kind else this.enabled - kind)

    companion object {

        /** What a fresh install wants: the rest timer, and nothing else. */
        val DEFAULT_ENABLED: Set<NotificationKind> = setOf(NotificationKind.REST_TIMER)
    }
}
