package com.titan.core.domain.usecase

import com.titan.core.domain.model.SwitchTitanResult
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import kotlinx.coroutines.flow.first

/** Makes one of the user's titans the active one, from the roster. */
class SwitchActiveTitanUseCase(
    private val petRepository: PetRepository,
    private val titanLifeRepository: TitanLifeRepository,
) {

    suspend operator fun invoke(petId: Long): SwitchTitanResult {
        val pet = petRepository.observeAll().first().firstOrNull { it.id == petId }
            ?: return SwitchTitanResult.NotFound
        if (pet.isActive) return SwitchTitanResult.AlreadyActive
        return if (titanLifeRepository.activate(petId)) {
            SwitchTitanResult.Switched(pet.copy(isActive = true))
        } else {
            SwitchTitanResult.NotFound
        }
    }
}
