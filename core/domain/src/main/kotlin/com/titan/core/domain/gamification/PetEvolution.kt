package com.titan.core.domain.gamification

import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetSpecies
import com.titan.core.domain.model.PetStage

/**
 * The forms a species takes and the one a pet has taken: species, then stage, then — from
 * [PetStage.ADULT] on — the [PetBranch] stored on the pet.
 *
 * ### Read from what is stored, never from live data
 *
 * [formOf] reads the pet's stage (its XP) and its stored branch, nothing else: a pet's form does
 * not move because its training this month looks different. The branch and the steadfast mark
 * are written once, by the growth that reaches their stage (`GrowPetUseCase`), or for a pet that
 * reached it before either existed, by `SettlePetEvolutionUseCase` from its history.
 */
object PetEvolution {

    /** The stage a pet branches at. */
    val BRANCH_STAGE: PetStage = PetStage.ADULT

    /** Every form [species] takes, youngest first: the hatchling, the juvenile, then each branch's adult and titan. */
    fun formsOf(species: PetSpecies): List<PetForm> =
        PetStage.entries.flatMap { stage ->
            if (stage < BRANCH_STAGE) {
                listOf(PetForm(species.id, stage, branch = null))
            } else {
                PetBranch.entries.map { PetForm(species.id, stage, it) }
            }
        }

    /**
     * The form [pet] has taken, or **null** for a species this build does not know — a pet from
     * a newer build, restored, which is drawn as the classic titan.
     *
     * A pet past the branch stage with no branch stored yet reads as its juvenile form: the
     * branch is decided from its history before anything shows which way it went.
     */
    fun formOf(pet: Pet): PetForm? {
        PetSpeciesCatalogue.byId(pet.speciesId) ?: return null
        val stage = pet.stage
        return when {
            stage < BRANCH_STAGE -> PetForm(pet.speciesId, stage, branch = null)
            pet.branch == null -> PetForm(pet.speciesId, PetStage.entries[BRANCH_STAGE.ordinal - 1], branch = null)
            else -> PetForm(pet.speciesId, stage, pet.branch)
        }
    }

    /**
     * The form [pet] has evolved into that the user has not been shown yet, or null when there
     * is none: the hatchling is what the egg revealed, and an unknown species does not evolve.
     */
    fun revealOf(pet: Pet): PetForm? =
        formOf(pet)?.takeIf { it.key != (pet.formSeen ?: PetForm(pet.speciesId, PetStage.HATCHLING, null).key) }

    /**
     * The last form the user was shown [pet] as, which [revealOf] evolved from: the hatchling when
     * none is recorded, or null for a species or a form this build does not know.
     */
    fun lastSeenOf(pet: Pet): PetForm? {
        val forms = PetSpeciesCatalogue.byId(pet.speciesId)?.let(::formsOf).orEmpty()
        return if (pet.formSeen == null) forms.firstOrNull() else forms.firstOrNull { it.key == pet.formSeen }
    }

    /** Whether [pet] is past the branch stage with no branch stored: one `SettlePetEvolutionUseCase` decides. */
    fun isUnsettled(pet: Pet): Boolean = pet.stage >= BRANCH_STAGE && pet.branch == null

    /** Whether [pet] shows which way it is leaning: from [PetBranchRules.LEAN_FROM_LEVEL] until it branches. */
    fun isLeaning(pet: Pet): Boolean =
        pet.branch == null && pet.level >= PetBranchRules.LEAN_FROM_LEVEL && pet.stage < BRANCH_STAGE
}
