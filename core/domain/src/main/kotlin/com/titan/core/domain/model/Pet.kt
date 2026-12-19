package com.titan.core.domain.model

import com.titan.core.domain.gamification.XpCalculator
import java.time.Instant

/**
 * A companion the user hatched from a pet egg.
 *
 * @property id the pet's own local row id.
 * @property speciesId the catalogue's stable key for what hatched.
 * @property hatchedAt when the egg was hatched.
 * @property xp the pet's lifetime XP, in `0..`[XpCalculator.MAX_TOTAL_XP].
 * @property stats what training has built, before anything worn is counted.
 * @property nickname what the user calls it, already through [com.titan.core.domain.gamification.PetNickname]'s rule,
 *   or null for the species' own name.
 * @property isActive whether this is the one pet that grows when a workout finishes.
 * @property branch which way it grew at [PetStage.ADULT], set once in the transaction that carried it there; null
 *   before, and for a pet that reached the stage before branches existed until `SettlePetEvolutionUseCase` reads it off
 *   the pet's history.
 * @property steadfast whether it trained in at least three weeks out of four from its hatch to [PetStage.TITAN].
 * @property formSeen the key of the last form the user was shown this pet evolve into, or null for none.
 */
data class Pet(
    val id: Long,
    val speciesId: String,
    val hatchedAt: Instant,
    val xp: Long,
    val stats: PetStats,
    val nickname: String?,
    val isActive: Boolean,
    val branch: PetBranch? = null,
    val steadfast: Boolean = false,
    val formSeen: String? = null,
) {

    init {
        require(xp >= 0) { "a pet's xp cannot be negative, was $xp" }
        require(xp <= XpCalculator.MAX_TOTAL_XP) { "a pet's xp cannot pass ${XpCalculator.MAX_TOTAL_XP}, was $xp" }
    }
}
