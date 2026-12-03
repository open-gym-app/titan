package com.titan.core.domain.usecase

import com.titan.core.domain.model.HomeResult
import com.titan.core.domain.model.TitanPlace
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.UnlockRepository
import kotlinx.coroutines.flow.first

/**
 * Makes an owned place a pet's home, or leaves it homeless.
 *
 * A home is a backdrop, nothing more: like gear, nothing here touches a stat, a vital, power or
 * which activities the titan can choose.
 */
class ChooseHomeUseCase(
    private val petRepository: PetRepository,
    private val unlockRepository: UnlockRepository,
    private val loadoutRepository: LoadoutRepository,
) {

    /** Makes [placeKey] [petId]'s home, replacing the one it had. */
    suspend operator fun invoke(
        petId: Long,
        placeKey: String,
    ): HomeResult {
        val place = TitanPlace.byKey(placeKey) ?: return HomeResult.NotPlace
        if (petRepository.observeAll().first().none { it.id == petId }) return HomeResult.NotFound
        if (place !in TitanPlace.owned(unlockRepository.observeUnlocked().first())) {
            return HomeResult.Locked(place.condition)
        }

        loadoutRepository.wear(petId, TitanPlace.HOME_SLOT, place.key)
        return HomeResult.Chosen(place)
    }

    /** Clears [petId]'s home, so it is drawn on the plain stage again. Does nothing without one. */
    suspend fun leave(petId: Long) = loadoutRepository.takeOff(petId, TitanPlace.HOME_SLOT)
}
