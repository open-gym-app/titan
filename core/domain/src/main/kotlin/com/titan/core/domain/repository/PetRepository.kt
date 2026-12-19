package com.titan.core.domain.repository

import com.titan.core.domain.model.HatchedPet
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetGrowth
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/** The pets the user has hatched. */
interface PetRepository {

    /** Every pet, the active one first, then the rest in the order their rows were written. */
    fun observeAll(): Flow<List<Pet>>

    /** The active pet, or null when there is none. */
    fun observeActive(): Flow<Pet?>

    /** How many pets the user has. */
    suspend fun count(): Int

    /**
     * Sets what pet [id] is called.
     *
     * @param nickname a name already through [com.titan.core.domain.gamification.PetNickname.validate], or null to go
     *   back to the species' own name.
     * @return false, having changed nothing, if no pet has that id.
     * @throws IllegalArgumentException if [nickname] does not pass the rule as given.
     */
    suspend fun rename(
        id: Long,
        nickname: String?,
    ): Boolean

    /**
     * Lets pet [id] go, for good: it leaves every read, its loadout is emptied and, if it was the active pet, the
     * oldest pet still kept becomes active, resumed from the fuel it was paused on
     * ([com.titan.core.domain.gamification.TitanPause]).
     *
     * @return false, having changed nothing, if no kept pet has that id.
     */
    suspend fun release(
        id: Long,
        at: Instant,
    ): Boolean

    /** The pet hatched from drop row [collectedItemId], released or not, or null if that row has hatched nothing. */
    suspend fun findByEgg(collectedItemId: Long): Pet?

    /**
     * Writes the pet hatched from [collectedItemId], in one transaction.
     *
     * @throws IllegalStateException if the write is refused and no pet names the egg.
     */
    suspend fun hatch(
        collectedItemId: Long,
        speciesId: String,
        hatchedAt: Instant,
    ): HatchedPet

    /**
     * Adds [gain] to the active pet, as one transactional read-modify-write.
     *
     * @return what the write did, or null — having written nothing — when there is no active pet.
     */
    suspend fun grow(
        gain: PetGain,
        evolution: PetEvolutionChoice?,
    ): PetGrowth?

    /**
     * Stores [evolution] on pet [petId] where nothing is stored yet: the branch if it has none, and the steadfast mark
     * with it when [PetEvolutionChoice.steadfast] is true and the pet is a titan.
     *
     * @return whether anything was written.
     */
    suspend fun settleEvolution(
        petId: Long,
        evolution: PetEvolutionChoice,
    ): Boolean

    /** Records that the user has been shown pet [petId] as the form keyed [formKey]. */
    suspend fun markFormSeen(
        petId: Long,
        formKey: String,
    )
}
