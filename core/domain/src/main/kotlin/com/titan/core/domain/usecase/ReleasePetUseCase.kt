package com.titan.core.domain.usecase

import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.time.Clock
import java.time.Instant

/**
 * Lets a titan go, for good — on its own, or as the other half of choosing between two.
 *
 * The user hatches eggs hoping for a rarer titan; one titan is active at a time, so a new one
 * means a choice. Releasing is the only way out of it, and it costs nothing the user earned: gear
 * stays unlocked for the next titan, and the egg stays spent.
 */
class ReleasePetUseCase(
    private val petRepository: PetRepository,
    private val clock: Clock,
) {

    /** Releases [petId]. False, having changed nothing, if no kept pet has that id. */
    suspend operator fun invoke(petId: Long): Boolean =
        petRepository.release(petId, Instant.ofEpochMilli(clock.nowMillis()))

    /**
     * Keeps [keep] as the active titan and releases [release]: the answer to "which one?" after
     * a hatch. False, having changed nothing, when the two are one pet or [release] is not kept.
     */
    suspend fun keep(
        keep: Long,
        release: Long,
    ): Boolean {
        if (keep == release || !invoke(release)) return false
        petRepository.setActive(keep)
        return true
    }
}
