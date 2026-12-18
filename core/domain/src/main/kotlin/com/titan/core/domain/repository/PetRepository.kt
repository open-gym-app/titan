package com.titan.core.domain.repository

import com.titan.core.domain.model.HatchedPet
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetGrowth
import com.titan.core.domain.model.PetStage
import kotlinx.coroutines.flow.Flow
import java.time.Instant

/**
 * The pets the user has hatched — *titans*, on screen.
 *
 * ### Released pets are gone from every read but [findByEgg]
 *
 * A pet the user lets go ([release]) is kept as a row, so the egg it hatched from stays spent, and
 * is otherwise as good as deleted: [observeAll], [observeActive] and [count] pass over it.
 *
 * ### One active pet at most, and the read does not trust that
 *
 * The store cannot express "at most one row flagged active" as a constraint, so [setActive] holds
 * it by clearing and setting inside one transaction. A restored file or a bug could still leave
 * two rows flagged; every read here degrades rather than trusts — **the lowest id is the active
 * one**, and the others read back as inactive.
 *
 * ### Values are degraded on the way out
 *
 * A row can hold what a hand-edited backup put there. XP and stats are clamped into their ranges
 * and a nickname that fails [com.titan.core.domain.gamification.PetNickname]'s rule reads as
 * null, so no caller meets a [Pet] its own constructor would refuse.
 */
interface PetRepository {

    /** Every pet, the active one first, then the rest in the order their rows were written. */
    fun observeAll(): Flow<List<Pet>>

    /** The active pet, or null when there is none. */
    fun observeActive(): Flow<Pet?>

    /** How many pets the user has. */
    suspend fun count(): Int

    /**
     * Makes [id] the active pet and every other pet inactive, in one transaction.
     *
     * @return false, having changed nothing, if no pet has that id.
     */
    suspend fun setActive(id: Long): Boolean

    /**
     * Sets what pet [id] is called.
     *
     * @param nickname a name already through
     *   [com.titan.core.domain.gamification.PetNickname.validate], or null to go back to the
     *   species' own name.
     * @return false, having changed nothing, if no pet has that id.
     * @throws IllegalArgumentException if [nickname] does not pass the rule as given. The rule is
     *   the caller's to apply, where its reason can be shown; this is the backstop.
     */
    suspend fun rename(
        id: Long,
        nickname: String?,
    ): Boolean

    /**
     * Lets pet [id] go, for good: it leaves every read, its loadout is emptied and, if it was the
     * active pet, the oldest pet still kept becomes active. The gear it wore stays the user's to
     * put on another pet; the egg it hatched from stays spent.
     *
     * @return false, having changed nothing, if no kept pet has that id.
     */
    suspend fun release(
        id: Long,
        at: Instant,
    ): Boolean

    /**
     * The pet hatched from drop row [collectedItemId], released or not, or null if that row has
     * hatched nothing.
     */
    suspend fun findByEgg(collectedItemId: Long): Pet?

    /**
     * Writes the pet hatched from [collectedItemId], in one transaction.
     *
     * A new pet starts at zero — no XP, no stats, no nickname — and **becomes active when no
     * other pet is**, in the same transaction as its insert; otherwise it joins inactive. That
     * makes the first pet active, and also the next one hatched after a restore that left none
     * flagged.
     *
     * The store refuses a second pet from one egg. A call that loses that race is not an error:
     * it is answered with the pet that won, [HatchedPet.isNew] false.
     *
     * @throws IllegalStateException if the write is refused and no pet names the egg — the drop
     *   row is not there, which the caller checks first.
     */
    suspend fun hatch(
        collectedItemId: Long,
        speciesId: String,
        hatchedAt: Instant,
    ): HatchedPet

    /**
     * Adds [gain] to the active pet, as one transactional read-modify-write, so two cascades
     * cannot lose an update.
     *
     * XP stops at the curve's ceiling and each stat at its bound; the growth returned reports
     * what was actually added.
     *
     * When the growth carries the pet into [PetStage.ADULT] with no branch, [evolution]'s branch
     * is stored with it; into [PetStage.TITAN], its steadfast mark — in the same transaction, so a
     * pet is never at a stage without what that stage decided. A pet already past [PetStage.ADULT]
     * with no branch stores both that its stage decides. Neither is changed once stored.
     *
     * @return what the write did, or null — having written nothing — when there is no active pet.
     */
    suspend fun grow(
        gain: PetGain,
        evolution: PetEvolutionChoice?,
    ): PetGrowth?

    /**
     * Stores [evolution] on pet [petId] where nothing is stored yet: the branch if it has none,
     * and the steadfast mark with it when [PetEvolutionChoice.steadfast] is true and the pet is a
     * titan. For a pet that reached those stages before they decided anything.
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
