package com.titan.core.domain.usecase

import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.time.Clock
import java.time.Instant

/** Lets a titan go, for good. */
class ReleasePetUseCase(
    private val petRepository: PetRepository,
    private val clock: Clock,
) {

    /** Releases [petId]. */
    suspend operator fun invoke(petId: Long): Boolean =
        petRepository.release(petId, Instant.ofEpochMilli(clock.nowMillis()))
}
