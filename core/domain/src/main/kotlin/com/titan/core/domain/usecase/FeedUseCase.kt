package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.model.FeedEffect
import com.titan.core.domain.model.FeedResult
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.TitanLifeRepository

/**
 * Feeds the titan one item of a food from the pantry.
 *
 * The meal *is* the pantry's record of the item eaten: the simulation reads it back as fuel at the
 * moment it was eaten, so there is no fuel figure to write beside it. The **oldest** copy is eaten,
 * so a newer drop keeps its "new" mark. The stock read, the fuel read and the consume are one
 * transaction, so two feeds of the last item give one [FeedResult.Fed] and one
 * [FeedResult.OutOfStock]. A pet that is not there, or is paused because another is active, is
 * [FeedResult.NotFound] whatever the stock, and an empty shelf is out of stock even for a full titan.
 */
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
