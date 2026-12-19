package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.XpAward
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.repository.GamificationRepository

/** Prices one [XpEvent], banks it, and says whether it levelled the user up. */
class AwardXpUseCase(private val gamificationRepository: GamificationRepository) {

    /** Awards [event]'s points and returns where that left the user. */
    suspend operator fun invoke(event: XpEvent): XpAward =
        gamificationRepository.addXp(
            delta = XpCalculator.xpFor(event),
            levelForTotalXp = XpCalculator::levelForTotalXp,
        )
}
