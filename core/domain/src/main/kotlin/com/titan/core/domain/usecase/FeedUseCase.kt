package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.model.FeedEffect
import com.titan.core.domain.model.FeedResult
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.TitanLifeRepository

/** Feeds the titan one item of a food from the pantry. */
class FeedUseCase(
    private val pantryRepository: PantryRepository,
    private val titanLifeRepository: TitanLifeRepository,
) {

    suspend operator fun invoke(
        petId: Long,
        foodId: String,
    ): FeedResult {
        val food = Collectibles.byId(foodId)?.takeIf { it.kind == CollectibleKind.FOOD } ?: return FeedResult.NotFood
        val fuel = checkNotNull(food.fuel) { "$foodId is a food without fuel" }

        return pantryRepository.atomically {
            titanLifeRepository.update(petId) { life, now ->
                val item = pantryRepository.oldestInStock(foodId)
                when {
                    item == null -> FeedResult.OutOfStock

                    life.fuel >= TitanFuel.MAX -> FeedResult.Full

                    else -> {
                        pantryRepository.consume(item, petId, fedAt = now)
                        FeedResult.Fed(FeedEffect(before = life.fuel, after = minOf(life.fuel + fuel, TitanFuel.MAX)))
                    }
                }
            } ?: FeedResult.NotFound
        }
    }
}
