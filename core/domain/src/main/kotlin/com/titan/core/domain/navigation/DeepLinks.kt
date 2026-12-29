package com.titan.core.domain.navigation

/**
 * The app's own address space: the `titan://` URIs anything outside the app uses to point at a screen inside it. A
 * string literal on each side is a link that opens nothing the day one of them is edited, and it fails silently — a tap
 * that does nothing.
 */
object DeepLinks {

    /** The scheme every one of these carries. */
    const val SCHEME: String = "titan"

    /** The host the session flow's links sit under. */
    const val SESSION_HOST: String = "session"

    /** The host the progression screens sit under. */
    const val PROGRESSION_HOST: String = "progression"

    /** The host the settings screens sit under. */
    const val SETTINGS_HOST: String = "settings"

    /** Setting a workout up: `titan://session/new`. */
    const val NEW_SESSION: String = "$SCHEME://$SESSION_HOST/new"

    /** The workout in progress, without its id: `titan://session/active`. */
    const val ACTIVE_SESSION: String = "$SCHEME://$SESSION_HOST/active"

    /** The workout in progress: `titan://session/active/42`. */
    fun activeSession(sessionId: Long): String = "$ACTIVE_SESSION/$sessionId"

    /** The quest log: `titan://progression/quests`. */
    const val QUEST_LOG: String = "$SCHEME://$PROGRESSION_HOST/quests"

    /** The import from another app: `titan://settings/import`. */
    const val HISTORY_IMPORT: String = "$SCHEME://$SETTINGS_HOST/import"

    /** The Titan tab. */
    const val TITANS: String = "$SCHEME://$PROGRESSION_HOST/titans"
}
