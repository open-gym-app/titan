package com.titan.core.domain.usecase

import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.time.Clock
import java.time.Instant

/**
 * Lets a titan go, for good — an explicit act from the roster, asked and confirmed there.
 *
 * Hatching never asks for one: every titan hatched joins the roster. Releasing costs nothing the
 * user earned: gear stays unlocked for the other titans, and the egg stays spent. Letting the
 * active titan go makes the oldest one left active, picking up from the fuel it was paused on.
 */
class ReleasePetUseCase(
    private val petRepository: PetRepository,
    private val clock: Clock,
) {

    /** Releases [petId]. False, having changed nothing, if no kept pet has that id. */
    suspend operator fun invoke(petId: Long): Boolean =
        petRepository.release(petId, Instant.ofEpochMilli(clock.nowMillis()))
}
