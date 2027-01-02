package com.titan.core.domain.repository

import com.titan.core.domain.model.SessionRef

/** The one session being closed out, stored until its rewards are paid. */
interface PendingRewardsRepository {

    /** Replaces the stored session with [session], atomically. */
    suspend fun save(session: SessionRef)

    /** The stored session, or null when there is none, or none that can be read. */
    suspend fun load(): SessionRef?

    /** Forgets the stored session. A no-op when there is none. */
    suspend fun clear()
}
