package com.titan.core.domain.healthconnect

/**
 * Whether the user has agreed to share their sets, reps and weights with Health Connect.
 *
 * The one thing about this integration a permission cannot answer: sets travel inside the exercise
 * session, under the permission a user who connected before Titan shared sets has already granted,
 * on the promise that it would not carry them. Until they agree, it does not.
 *
 * Cleared with the rest of the settings by "delete all data".
 */
interface HealthConnectSetsConsent {

    suspend fun isGiven(): Boolean

    suspend fun set(given: Boolean)
}
