package com.titan.core.domain.repository

import com.titan.core.domain.model.TemplateDraft

/** The one template being written, saved. */
interface TemplateDraftRepository {

    /**
     * Replaces the stored draft with [draft], atomically: a reader concurrent with this call, or one that comes back
     * after the process died in the middle of it, sees either the whole previous draft or the whole new one.
     */
    suspend fun save(draft: TemplateDraft)

    /** The stored draft, or null when there is none to restore. */
    suspend fun load(): TemplateDraft?

    /** Discards the draft. */
    suspend fun clear()
}
