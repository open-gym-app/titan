package com.titan.core.domain.repository

import com.titan.core.domain.model.CollectedItem
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** What the user has actually been dropped. */
interface CollectedItemRepository {

    /**
     * The most recent [limit] drops, newest first, food left out.
     *
     * @param limit how many drops to return, at least 1.
     * @throws IllegalArgumentException if [limit] is under 1, and from this call.
     */
    fun observeRecent(limit: Int): Flow<List<CollectedItem>>

    /**
     * Writes down that [collectibleId] dropped, from [source], at [acquiredAt].
     *
     * @param collectibleId the catalogue's stable key for what dropped.
     * @param source the stable key of the trigger that produced the drop.
     * @param acquiredAt when the triggering event happened, not when this is called.
     */
    suspend fun recordDrop(
        collectibleId: String,
        source: String,
        acquiredAt: Instant,
        sessionId: Long?,
    )

    /** The drop row [id] names, or null if there is none. */
    suspend fun find(id: Long): CollectedItem?

    /** The pet eggs no pet has hatched from yet, oldest drop first. */
    fun observeUnhatchedEggs(): Flow<List<CollectedItem>>
}
