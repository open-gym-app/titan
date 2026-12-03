package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.gamification.TitanRules
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.model.FeedResult
import com.titan.core.domain.model.TitanChange
import com.titan.core.domain.model.TitanVitals
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.TitanStateRepository

/**
 * Feeds the titan one item of a food from the pantry.
 *
 * The **oldest** copy is eaten, so a newer drop keeps its "new" mark. The consume, the vital
 * write and the switch to eating are one transaction, so two feeds of the last item give one
 * [FeedResult.Fed] and one [FeedResult.OutOfStock]. A pet that is not there is
 * [FeedResult.NotFound] whatever the stock, and an empty shelf is out of stock even for a full
 * titan. The effect applied is exactly [TitanRules.previewFeed]'s for the same state, which is
 * what the feed sheet shows before the tap.
 */
class FeedUseCase(
    private val pantryRepository: PantryRepository,
    private val titanStateRepository: TitanStateRepository,
) {

    suspend operator fun invoke(
        petId: Long,
        foodId: String,
    ): FeedResult {
        val food = Collectibles.byId(foodId)?.takeIf { it.kind == CollectibleKind.FOOD } ?: return FeedResult.NotFood

        return pantryRepository.atomically {
            // Looked up here because [modify]'s change cannot suspend, but only acted on inside
            // it: a pet that is not there answers NotFound before an empty shelf is considered.
            val item = pantryRepository.oldestInStock(foodId)
            var meal: Pair<Long, Long>? = null
            val result = titanStateRepository.modify(petId) { state, now ->
                when {
                    item == null -> TitanChange(state = null, result = FeedResult.OutOfStock)

                    state.vitals.fuel >= TitanVitals.MAX -> TitanChange(state = null, result = FeedResult.Full)

                    else -> {
                        meal = item to now
                        val (fed, effect) = TitanRules.feed(state, food, now)
                        TitanChange(state = fed, result = FeedResult.Fed(effect))
                    }
                }
            } ?: return@atomically FeedResult.NotFound
            meal?.let { (eaten, fedAt) -> pantryRepository.consume(eaten, petId, fedAt) }
            result
        }
    }
}
