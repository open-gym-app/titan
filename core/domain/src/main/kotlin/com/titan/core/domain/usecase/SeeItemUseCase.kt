package com.titan.core.domain.usecase

import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.time.Clock

/** Marks an owned piece as seen the first time the user opens it in the inventory. */
class SeeItemUseCase(
    private val unlockRepository: UnlockRepository,
    private val clock: Clock,
) {
    suspend operator fun invoke(key: String) = unlockRepository.markItemSeen(key, at = clock.nowMillis())
}
