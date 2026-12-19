package com.titan.core.domain.repository

import com.titan.core.domain.model.PantryEntry
import kotlinx.coroutines.flow.Flow

/** The food the user holds, and what the titan has eaten of it. */
interface PantryRepository {

    /** Every food in the catalogue, in its order, with its stock. */
    fun observePantry(): Flow<List<PantryEntry>>

    /** The oldest drop of [foodId] still in stock, or null when there is none. */
    suspend fun oldestInStock(foodId: String): Long?

    /**
     * Records that [petId] ate drop row [collectedItemId] at [fedAt].
     *
     * @throws IllegalStateException if that row was already eaten: the store refuses it, and the caller reads the stock
     *   inside the same [atomically] block to avoid asking.
     */
    suspend fun consume(
        collectedItemId: Long,
        petId: Long,
        fedAt: Long,
    )

    /** Marks every drop of [foodId] held now as seen. */
    suspend fun markSeen(foodId: String)

    /** Runs [block] in one transaction. */
    suspend fun <T> atomically(block: suspend () -> T): T
}
