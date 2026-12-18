package com.titan.core.domain.repository

import kotlinx.coroutines.flow.Flow

/**
 * How each pet looks: the gear it wears, one key per body slot, and the habitat drawn behind it.
 *
 * Keys are stored as written. A row naming a slot, a gear or a habitat this build does not know —
 * a newer build's, restored — is kept; readers skip what they cannot name, and nothing deletes a
 * row for being unrecognised.
 */
interface LoadoutRepository {

    /** [petId]'s worn gear, by slot, as stored keys — unknown ones included. */
    fun observeLoadout(petId: Long): Flow<Map<String, String>>

    /**
     * Puts [key] in the slot [slotKey] names on [petId], replacing what was there. The caller
     * checks that the key belongs in the slot; this stores what it is given.
     *
     * @return the key the slot held before, or null if it was empty. Read in the write's own
     *   transaction, so two wears at once cannot both report the same piece as replaced.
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

    /**
     * Shows [habitatKey] behind [petId], or nothing for null. The caller checks the habitat is
     * owned; this stores what it is given.
     */
    suspend fun setBackdrop(
        petId: Long,
        habitatKey: String?,
    )
}
