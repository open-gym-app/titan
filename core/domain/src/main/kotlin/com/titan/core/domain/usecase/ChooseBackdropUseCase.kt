package com.titan.core.domain.usecase

import com.titan.core.domain.model.BackdropResult
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.UnlockRepository
import kotlinx.coroutines.flow.first

/** Picks the habitat drawn behind a pet, or clears it. */
class ChooseBackdropUseCase(
    private val petRepository: PetRepository,
    private val unlockRepository: UnlockRepository,
    private val loadoutRepository: LoadoutRepository,
) {

    /** Shows [habitatKey] behind [petId]. */
    suspend operator fun invoke(
        petId: Long,
        habitatKey: String,
    ): BackdropResult {
        val habitat = Habitat.byKey(habitatKey) ?: return BackdropResult.NotHabitat
        if (petRepository.observeAll().first().none { it.id == petId }) return BackdropResult.NotFound
        val owned = unlockRepository.observeUnlocked().first()
        if (!habitat.isOwned(owned)) return BackdropResult.Locked(habitat.condition)
        loadoutRepository.setBackdrop(petId, habitat.key)
        return BackdropResult.Shown
    }

    /** Shows nothing behind [petId]. */
    suspend fun clear(petId: Long) = loadoutRepository.setBackdrop(petId, null)
}
