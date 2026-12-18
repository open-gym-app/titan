package com.titan.feature.titan.roster

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.level
import com.titan.core.domain.gamification.stage
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.usecase.ReleasePetUseCase
import com.titan.core.domain.usecase.SwitchActiveTitanUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The roster: every titan the user keeps, and which one is active.
 *
 * Tapping a titan makes it the active one ([SwitchActiveTitanUseCase]): it lives, eats and grows
 * from workouts, and the one before it is paused where it stands. Letting a titan go is asked
 * here and confirmed; the titan waiting on the confirmation survives process death through
 * [SavedStateHandle].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class RosterViewModel @Inject constructor(
    private val petRepository: PetRepository,
    private val titanLifeRepository: TitanLifeRepository,
    private val loadoutRepository: LoadoutRepository,
    private val switchActive: SwitchActiveTitanUseCase,
    private val releasePet: ReleasePetUseCase,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** How often the open roster re-reads the active titan, so its fuel moves without a write. */
    internal var refresh: Duration = 30.seconds

    private val releasing = savedStateHandle.getStateFlow<Long?>(RELEASE_KEY, null)

    val uiState: StateFlow<RosterUiState> =
        petRepository.observeAll()
            .flatMapLatest { pets -> titans(pets) }
            .let { titans ->
                combine(titans, releasing) { all, release ->
                    RosterUiState.Ready(titans = all, releasing = all.firstOrNull { it.petId == release })
                }
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), RosterUiState.Loading)

    fun onEvent(event: RosterEvent) {
        when (event) {
            is RosterEvent.Select -> viewModelScope.launch { switchActive(event.petId) }

            is RosterEvent.StartRelease -> savedStateHandle[RELEASE_KEY] = event.petId

            RosterEvent.CancelRelease -> savedStateHandle[RELEASE_KEY] = null

            RosterEvent.ConfirmRelease -> {
                val petId = releasing.value ?: return
                savedStateHandle[RELEASE_KEY] = null
                viewModelScope.launch { releasePet(petId) }
            }
        }
    }

    /** Each titan with its own gear and fuel, in the order they hatched, so a switch moves no row. */
    private fun titans(pets: List<Pet>): Flow<List<RosterTitan>> {
        if (pets.isEmpty()) return flowOf(emptyList())
        val rows = pets.sortedBy { it.id }.map { pet ->
            combine(loadoutRepository.observeLoadout(pet.id), life(pet)) { loadout, life ->
                RosterTitan(
                    petId = pet.id,
                    speciesId = pet.speciesId,
                    name = pet.nickname,
                    level = pet.level,
                    stage = pet.stage,
                    branch = pet.branch,
                    fuel = life?.fuel ?: 0,
                    active = pet.isActive,
                    worn = Gear.wornIn(loadout).map { it.key },
                    form = PetEvolution.formOf(pet),
                    steadfast = pet.steadfast,
                )
            }
        }
        return combine(rows) { it.toList() }
    }

    /** [pet]'s life, re-read every [refresh] for the active titan; a paused one's does not move. */
    private fun life(pet: Pet): Flow<TitanLife?> =
        if (pet.isActive) {
            ticker().flatMapLatest { titanLifeRepository.observe(pet.id) }
        } else {
            titanLifeRepository.observe(pet.id)
        }

    private fun ticker(): Flow<Unit> =
        flow {
            while (true) {
                emit(Unit)
                delay(refresh)
            }
        }

    private companion object {
        const val RELEASE_KEY = "titan_roster_release"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
