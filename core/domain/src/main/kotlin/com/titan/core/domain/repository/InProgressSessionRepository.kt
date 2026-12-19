package com.titan.core.domain.repository

import com.titan.core.domain.model.ActiveSession

/** The single in-progress workout draft, saved. */
interface InProgressSessionRepository {

    /**
     * Replaces the stored draft with [session], atomically: a reader concurrent with this call, or one that comes back
     * after the process died in the middle of it, sees either the whole previous draft or the whole new one.
     */
    suspend fun save(session: ActiveSession)

    /** The stored draft, or null when there is none to restore. */
    suspend fun load(): ActiveSession?

    /** Discards the draft. A no-op when there is no draft; clearing twice is not an error. */
    suspend fun clear()
}
