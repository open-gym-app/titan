package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.DropTableEvaluator
import com.titan.core.domain.gamification.FoodDrop
import com.titan.core.domain.model.Collectible
import com.titan.core.domain.model.DropSource
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant

/**
 * Rolls a finished session's drop table once, and banks what came up.
 *
 * @property dropTable the engine, and the only place the odds live.
 * @property collectedItemRepository where a drop is written.
 * @property gamificationRepository the claim, and nothing else this uses.
 * @property petRepository whether the user owns a titan.
 * @property sessionRepository the session's sets, which size the food.
 * @property foodDrop how much food a session's sets earn, and which.
 */
class LootRollUseCase(
    private val dropTable: DropTableEvaluator,
    private val collectedItemRepository: CollectedItemRepository,
    private val gamificationRepository: GamificationRepository,
    private val petRepository: PetRepository,
    private val sessionRepository: SessionRepository,
    private val foodDrop: FoodDrop = FoodDrop(),
) {

    /** The trophy roll alone, as it has always been answered. */
    suspend operator fun invoke(
        sessionId: Long,
        finishedAt: Instant,
    ): Collectible? = roll(sessionId, finishedAt).drop

    /**
     * Rolls the session's drops: the trophy roll, and — for a user who owns a titan — the food.
     *
     * @param paysFood false for a workout trained in another app, which feeds no titan.
     * @param into where each collectible goes once its row is written, in the order written.
     */
    suspend fun roll(
        sessionId: Long,
        finishedAt: Instant,
        paysFood: Boolean = true,
        into: MutableList<Collectible> = mutableListOf(),
    ): LootRoll {
        val sets = if (paysFood) setsOfATitansSession(sessionId) else null

        return withContext(NonCancellable) {
            if (!gamificationRepository.claimSessionLoot(sessionId)) return@withContext LootRoll.NOTHING

            val drop = dropTable.roll(DropSource.SESSION_FINISHED)
            drop?.let { record(it, sessionId, finishedAt, into) }
            val food = sets?.let(foodDrop::roll).orEmpty()
            food.forEach { record(it, sessionId, finishedAt, into) }
            LootRoll(drop = drop, food = food)
        }
    }

    /** The session's sets when the user owns a titan to feed, or null when no food is drawn. */
    private suspend fun setsOfATitansSession(sessionId: Long): List<WorkoutSet>? =
        if (petRepository.count() > 0) {
            sessionRepository.getSetsForSession(sessionId).first()
        } else {
            null
        }

    private suspend fun record(
        collectible: Collectible,
        sessionId: Long,
        finishedAt: Instant,
        into: MutableList<Collectible>,
    ) {
        collectedItemRepository.recordDrop(
            collectibleId = collectible.id,
            source = DropSource.SESSION_FINISHED.key,
            acquiredAt = finishedAt,
            sessionId = sessionId,
        )
        into += collectible
    }
}

/**
 * What a session's roll produced.
 *
 * @property drop the trophy roll's answer, or null for the ordinary session that drops nothing.
 * @property food the food it paid, in the order drawn; empty with no titan to feed.
 */
data class LootRoll(
    val drop: Collectible?,
    val food: List<Collectible>,
) {

    companion object {

        /** A roll refused at the claim: nothing at all. */
        val NOTHING = LootRoll(drop = null, food = emptyList())
    }
}
