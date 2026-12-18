package com.titan.core.domain.usecase

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.domain.repository.UnlockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

/** The unlock store, in memory: owned keys with when they dropped, and one claim per event. */
class FakeUnlockRepository : UnlockRepository {

    private val held = MutableStateFlow<Map<String, Long>>(emptyMap())
    private val origins = MutableStateFlow<Map<String, String>>(emptyMap())
    private val seen = MutableStateFlow<Map<String, Long>>(emptyMap())

    /** When each stored piece was first opened in the inventory. */
    val seenAt: Map<String, Long> get() = seen.value
    private val claims = MutableStateFlow<Map<String, Claim>>(emptyMap())

    /** One claim: what the event dropped, when, and whether its reveal has played. */
    data class Claim(
        val itemKey: String?,
        val rolledAt: Long,
        val seen: Boolean,
    )

    /** Every key held, with when it was dropped. */
    val unlocked: Map<String, Long> get() = held.value

    /** Every claim, by event key, in the order they were taken. */
    val claimed: Map<String, Claim> get() = claims.value

    /** A key owned as a restore or a version 2 unlock writes it, with no claim behind it. */
    fun own(
        key: String,
        at: Long = 0,
    ) {
        held.value += key to at
    }

    override fun observeUnlocked(): Flow<Set<String>> = held.map { it.keys }

    override fun observeOwned(): Flow<List<OwnedItem>> =
        combine(held, origins, seen) { keys, from, opened ->
            keys.map { (key, at) -> OwnedItem(key, at, from[key], opened[key]) }
        }

    override suspend fun markItemSeen(
        key: String,
        at: Long,
    ) {
        if (key in held.value && key !in seen.value) seen.value += key to at
    }

    override suspend fun claimDrop(
        event: DropEvent,
        at: Long,
        roll: (owned: Set<String>) -> String?,
    ): UnlockRepository.ClaimResult {
        if (event.key in claims.value) return UnlockRepository.ClaimResult.AlreadyClaimed
        val key = roll(held.value.keys)
        claims.value += event.key to Claim(key, at, seen = key == null)
        if (key != null && key !in held.value) {
            held.value += key to at
            origins.value += key to event.key
        }
        return UnlockRepository.ClaimResult.Rolled(key)
    }

    override suspend fun claimedEvents(): Set<String> = claims.value.keys

    override fun observeUnseenDrops(): Flow<List<UnseenDrop>> =
        claims.map { all ->
            all.entries
                .filter { (_, claim) -> claim.itemKey != null && !claim.seen }
                .map { (event, claim) -> UnseenDrop(event, claim.itemKey!!, claim.rolledAt) }
                .sortedBy { it.droppedAt }
        }

    override suspend fun markSeen(eventKeys: List<String>) {
        claims.value = claims.value.mapValues { (key, claim) ->
            if (key in eventKeys) claim.copy(seen = true) else claim
        }
    }
}
