package com.titan.core.domain.usecase

import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.WearResult
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.UnlockRepository
import kotlinx.coroutines.flow.first

/** Puts a piece of gear on a pet, or takes it off. */
class WearGearUseCase(
    private val petRepository: PetRepository,
    private val unlockRepository: UnlockRepository,
    private val loadoutRepository: LoadoutRepository,
) {

    /** Wears [gearKey] on [petId]. */
    suspend fun wear(
        petId: Long,
        gearKey: String,
    ): WearResult {
        val gear = Gear.byKey(gearKey) ?: return WearResult.NotGear
        if (petRepository.observeAll().first().none { it.id == petId }) return WearResult.NotFound
        if (!gear.isOwned(unlockRepository.observeUnlocked().first())) return WearResult.Locked(gear.condition)

        val replaced = loadoutRepository.wear(petId, gear.slot.key, gear.key)?.let(Gear::byKey)
        return WearResult.Worn(replaced = replaced?.takeIf { it != gear })
    }

    /** Takes [gearKey] off [petId] wherever it is on; does nothing otherwise. */
    suspend fun takeOff(
        petId: Long,
        gearKey: String,
    ) {
        loadoutRepository.observeLoadout(petId).first()
            .filterValues { it == gearKey }
            .keys
            .forEach { slot -> loadoutRepository.takeOff(petId, slot) }
    }
}
