package com.titan.core.domain.healthconnect

/** Whether the user has agreed to share their sets, reps and weights with Health Connect. */
interface HealthConnectSetsConsent {

    suspend fun isGiven(): Boolean

    suspend fun set(given: Boolean)
}
