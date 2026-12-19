package com.titan.core.domain.repository

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.UnseenDrop
import kotlinx.coroutines.flow.Flow

/**
 * What the user owns for the titan beyond what it hatched with — gear and habitats, one key space — and the drops that
 * gave it to them.
 */
interface UnlockRepository {

    /** Every owned key that is stored: what a drop or a version 2 unlock gave. */
    fun observeUnlocked(): Flow<Set<String>>

    /** Every owned piece that is stored, with when and where it came from and whether it was seen. */
    fun observeOwned(): Flow<List<OwnedItem>>

    /** Marks the stored piece [key] seen at [at], the first time only. */
    suspend fun markItemSeen(
        key: String,
        at: Long,
    )

    /**
     * Rolls [event] once: if it has no claim yet, calls [roll] with every owned key stored and, in the same
     * transaction, stores the claim with what it returned and owns that key as of [at].
     *
     * @return the key it dropped, null for a roll that dropped nothing, and [AlreadyClaimed] for an event rolled
     *   before.
     */
    suspend fun claimDrop(
        event: DropEvent,
        at: Long,
        roll: (owned: Set<String>) -> String?,
    ): ClaimResult

    /** Every [DropEvent.key] rolled so far, whatever it dropped. */
    suspend fun claimedEvents(): Set<String>

    /** The drops not yet shown to the user, oldest first: what the reveal plays. */
    fun observeUnseenDrops(): Flow<List<UnseenDrop>>

    /** Marks the drops of [eventKeys] seen. */
    suspend fun markSeen(eventKeys: List<String>)

    /** What one [claimDrop] call did. */
    sealed interface ClaimResult {

        /** Rolled now: [key] dropped, or null for nothing. */
        data class Rolled(val key: String?) : ClaimResult

        /** Rolled before; nothing happened. */
        data object AlreadyClaimed : ClaimResult
    }
}
