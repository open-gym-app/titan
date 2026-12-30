package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.XpAward
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.model.XpGrant
import com.titan.core.domain.repository.GamificationRepository
import kotlinx.coroutines.CancellationException

/** Prices one [XpEvent], banks it, and says whether it levelled the user up. */
class AwardXpUseCase(private val gamificationRepository: GamificationRepository) {

    /** Awards [event]'s points and returns where that left the user. */
    suspend operator fun invoke(event: XpEvent): XpAward =
        gamificationRepository.addXp(
            delta = XpCalculator.xpFor(event),
            levelForTotalXp = XpCalculator::levelForTotalXp,
        )

    /**
     * Awards each of [events] in turn, in one write.
     *
     * @param into where each award lands once it is banked. If the write is refused they are banked one by one, up to
     *   the first refused.
     * @param inTransaction whether the caller holds a transaction. A refused write dooms it, so it is thrown instead.
     */
    suspend fun each(
        events: List<XpEvent>,
        into: MutableList<XpGrant>,
        inTransaction: Boolean,
    ) {
        val together = runCatching {
            gamificationRepository.addEachXp(events.map(XpCalculator::xpFor), XpCalculator::levelForTotalXp)
        }
        together.exceptionOrNull()?.let { if (inTransaction || it is CancellationException) throw it }
        val awards = together.getOrNull()
        if (awards != null) {
            events.zip(awards) { event, award -> into += XpGrant(event, award) }
        } else {
            events.forEach { event -> into += XpGrant(event, invoke(event)) }
        }
    }
}
