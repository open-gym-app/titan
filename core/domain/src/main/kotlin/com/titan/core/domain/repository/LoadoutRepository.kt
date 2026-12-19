package com.titan.core.domain.repository

import kotlinx.coroutines.flow.Flow

/** How each pet looks: the gear it wears, one key per body slot, and the habitat drawn behind it. */
interface LoadoutRepository {

    /** [petId]'s worn gear, by slot, as stored keys. */
    fun observeLoadout(petId: Long): Flow<Map<String, String>>

    /**
     * Puts [key] in the slot [slotKey] names on [petId], replacing what was there.
     *
     * @return the key the slot held before, or null if it was empty.
     */
    suspend fun wear(
        petId: Long,
        slotKey: String,
        key: String,
    ): String?

    /** Empties the slot [slotKey] names on [petId]. */
    suspend fun takeOff(
        petId: Long,
        slotKey: String,
    )

    /** The habitat key drawn behind [petId], as stored, or null for none. */
    fun observeBackdrop(petId: Long): Flow<String?>

    /** Shows [habitatKey] behind [petId], or nothing for null. */
    suspend fun setBackdrop(
        petId: Long,
        habitatKey: String?,
    )
}
