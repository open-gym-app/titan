package com.titan.core.domain.usecase

import com.titan.core.domain.model.SwitchTitanResult
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import kotlinx.coroutines.flow.first

/**
 * Makes one of the user's titans the active one, from the roster.
 *
 * The active titan is the one that lives — spends fuel, eats, is fed — and the one a workout's XP
 * goes to. The one it replaces is paused where it stands ([com.titan.core.domain.gamification.TitanPause]),
 * and the new one picks up from the fuel it was paused on, with no backlog of the time it sat out.
 * Gear the user owns is shared by every titan; what each wears stays its own.
 */
class SwitchActiveTitanUseCase(
    private val petRepository: PetRepository,
    private val titanLifeRepository: TitanLifeRepository,
) {

    suspend operator fun invoke(petId: Long): SwitchTitanResult {
        val pet = petRepository.observeAll().first().firstOrNull { it.id == petId }
            ?: return SwitchTitanResult.NotFound
        if (pet.isActive) return SwitchTitanResult.AlreadyActive
        // Checked again in the store's own transaction: a release landing in between is answered
        // there, having changed nothing.
        return if (titanLifeRepository.activate(petId)) {
            SwitchTitanResult.Switched(pet.copy(isActive = true))
        } else {
            SwitchTitanResult.NotFound
        }
    }
}
