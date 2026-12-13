package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.PetBranchRules
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetStages
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.gamification.stage
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetEvolutionChoice
import com.titan.core.domain.model.PetGain
import com.titan.core.domain.model.PetGrowth
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.PetStats
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PetRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * Grows the active pet from one finished session, once.
 *
 * ### The fence
 *
 * Growth is an increment, so a re-entered cascade would repeat it. It takes the answer the XP
 * and loot steps already take: a per-session claim, taken **before** the write, in one
 * uncancellable unit with it.
 *
 * **With no active pet the claim is still spent.** Otherwise hatching a first pet would let
 * every past session be re-entered and bill it retroactively — `session_loot_claim`'s rule that a
 * claim is spent whether or not the roll paid.
 *
 * The pet that grows is the one active when this runs.
 *
 * ### An imported workout spends its claim and grows nothing
 *
 * The same rule again, for training done in another app: the pet was not there for it. The
 * history import passes `grows = false`, which takes the claim — so no later replay of that
 * session can pay it either — and reads nothing.
 *
 * ### Evolution is decided by the growth that reaches it
 *
 * A growth that carries the pet into [PetStage.ADULT] picks its branch from the sessions in the
 * [PetBranchRules.WINDOW] up to this one ([PetBranchRules.pick]); one into [PetStage.TITAN] marks
 * it steadfast or not ([PetBranchRules.isSteadfast]). Both are read before the write — the
 * history read is the slow part — and stored by it, in its transaction
 * ([PetRepository.grow]); a growth that crosses neither reads no history.
 *
 * ### Null has five answers
 *
 * The session was already claimed, there is no active pet, the session holds no paid set, the
 * pet already stands at every bound the session paid into, or — as the pipeline reports it —
 * the step failed. None of them is something to draw: a growth that added nothing would read
 * as "+0" on a recap.
 */
class GrowPetUseCase(
    private val petRepository: PetRepository,
    private val gamificationRepository: GamificationRepository,
    private val history: ReadTrainingHistoryUseCase,
    private val decideEvolution: DecidePetEvolutionUseCase,
) {

    /**
     * Grows the active pet from [sessionId], or only spends the session's claim when [grows]
     * is false.
     */
    suspend operator fun invoke(
        sessionId: Long,
        grows: Boolean = true,
    ): PetGrowth? {
        if (!grows) {
            withContext(NonCancellable) { gamificationRepository.claimSessionPet(sessionId) }
            return null
        }

        // Read before the claim, as the XP step does: a read that throws leaves the claim
        // untaken, and the re-entered run pays in full.
        val gain = history.gainFor(sessionId)
        val evolution = petRepository.observeActive().first()?.let { evolutionFor(it, gain, sessionId) }

        return withContext(NonCancellable) {
            if (!gamificationRepository.claimSessionPet(sessionId)) return@withContext null
            if (gain.isNothing) return@withContext null
            petRepository.grow(gain, evolution)?.takeUnless { it.xpGained == 0L && it.statsGained == PetStats.ZERO }
        }
    }

    /** What [pet]'s history decides, if [gain] carries it into a stage that decides something. */
    private suspend fun evolutionFor(
        pet: Pet,
        gain: PetGain,
        sessionId: Long,
    ): PetEvolutionChoice? {
        val after = PetStages.stageForLevel(
            XpCalculator.levelForTotalXp((pet.xp + gain.xp).coerceAtMost(XpCalculator.MAX_TOTAL_XP)),
        )
        val branches = pet.branch == null && after >= PetEvolution.BRANCH_STAGE
        val titans = after == PetStage.TITAN && pet.stage < PetStage.TITAN
        if (!branches && !titans) return null

        // This session is the one that reaches the stage, so the window ends where it finished.
        val at = history.finishedAtOf(sessionId) ?: return null
        return decideEvolution(pet, at)
    }
}
