package com.titan.core.domain.healthconnect

/** The versions Titan's records are written to Health Connect under, which only ever climb. */
fun interface HealthConnectVersions {

    /** A version at least [atLeast] and above every one this has returned before, remembered before it is returned. */
    suspend fun next(atLeast: Long): Long
}
