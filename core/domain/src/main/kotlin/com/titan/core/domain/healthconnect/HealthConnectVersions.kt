package com.titan.core.domain.healthconnect

/**
 * The versions Titan's records are written to Health Connect under, which only ever climb.
 *
 * Health Connect keeps whichever write of a client record id carries the higher version and
 * ignores the other, so a rewrite under a version no higher than the last is dropped without a
 * word. A version read off the clock alone is that rewrite the moment the clock is set back —
 * by hand, or by a network time correction — between two writes: the record would stay as it was
 * until the clock caught up, while the app said it was shared. So each version is asked for here,
 * and is above every version this install has handed out before, whatever the clock now says.
 *
 * One sequence for every record rather than one per record: a version only has to beat the
 * record's own last one, and a version above all of them does, with nothing to keep per record.
 *
 * An interface for the reason [HealthConnect] is one: what remembers the last version is
 * Android storage, in `:core:data`.
 */
fun interface HealthConnectVersions {

    /**
     * A version at least [atLeast] and above every one this has returned before, remembered
     * before it is returned, so a write that follows it can never be outbid by one before it.
     */
    suspend fun next(atLeast: Long): Long
}
