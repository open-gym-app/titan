package com.titan.feature.titan.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.TitanPlace
import com.titan.core.domain.model.TitanVital
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanStateRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.usecase.ChooseHomeUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import com.titan.feature.titan.tab.SuppliesTab
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The inventory: the active titan's food, gear and places, one row each, with the titan drawn
 * above them so a feed or a wear shows on it at once.
 *
 * The same stores and use cases as the Titan tab's supplies grid, listed rather than tiled, and
 * every row says what it does. The selected tab survives process death through [SavedStateHandle].
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("LongParameterList")
class InventoryViewModel @Inject constructor(
    private val petRepository: PetRepository,
    private val titanStateRepository: TitanStateRepository,
    private val pantryRepository: PantryRepository,
    private val unlockRepository: UnlockRepository,
    private val loadoutRepository: LoadoutRepository,
    private val feed: FeedUseCase,
    private val wearGear: WearGearUseCase,
    private val chooseHome: ChooseHomeUseCase,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** How often the open screen re-reads the titan, so fuel moves without anything being written. */
    internal var refresh: Duration = 30.seconds

    private val tab = savedStateHandle.getStateFlow(TAB_KEY, SuppliesTab.FOOD.name)

    val uiState: StateFlow<InventoryUiState> =
        petRepository.observeActive()
            .flatMapLatest { pet -> if (pet == null) flowOf(InventoryUiState.NoTitan) else ready(pet) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), InventoryUiState.Loading)

    fun onEvent(event: InventoryEvent) {
        when (event) {
            is InventoryEvent.SelectTab -> savedStateHandle[TAB_KEY] = event.tab.name

            is InventoryEvent.Feed -> act { petId -> feed(petId, event.foodId) }

            is InventoryEvent.ToggleGear -> act { petId ->
                val worn = loadoutRepository.observeLoadout(petId).first().containsValue(event.gearKey)
                if (worn) wearGear.takeOff(petId, event.gearKey) else wearGear.wear(petId, event.gearKey)
            }

            is InventoryEvent.ToggleHome -> act { petId ->
                val home = TitanPlace.homeIn(loadoutRepository.observeLoadout(petId).first())
                if (home?.key == event.placeKey) chooseHome.leave(petId) else chooseHome(petId, event.placeKey)
            }
        }
    }

    private fun act(block: suspend (petId: Long) -> Unit) {
        viewModelScope.launch {
            val pet = petRepository.observeActive().first() ?: return@launch
            block(pet.id)
        }
    }

    private fun ready(pet: Pet): Flow<InventoryUiState> {
        val state = ticker().flatMapLatest { titanStateRepository.observe(pet.id) }.filterNotNull()
        return combine(
            state,
            pantryRepository.observePantry(),
            unlockRepository.observeUnlocked(),
            loadoutRepository.observeLoadout(pet.id),
            tab,
        ) { titan, pantry, unlocked, loadout, tab ->
            val owned = TitanPlace.owned(unlocked)
            val home = TitanPlace.homeIn(loadout)
            InventoryUiState.Ready(
                name = pet.nickname,
                speciesId = pet.speciesId,
                activity = titan.activity,
                place = TitanPlace.drawnAt(titan.activity, loadout),
                head = loadout["head"],
                face = loadout["face"],
                fuel = titan.vitals.fuel,
                fuelLow = titan.vitals.isLow(TitanVital.FUEL),
                tab = SuppliesTab.valueOf(tab),
                pantry = pantry.sortedByDescending { it.count > 0 },
                gear = Gear.entries
                    .map { GearEntry(it, owned = it.isOwned(unlocked), worn = loadout[it.slot.key] == it.key) }
                    .sortedByDescending { it.owned },
                places = TitanPlace.entries
                    .map { InventoryUiState.PlaceEntry(it, owned = it in owned, home = it == home) }
                    .sortedByDescending { it.owned },
            )
        }
    }

    private fun ticker(): Flow<Unit> =
        flow {
            while (true) {
                emit(Unit)
                delay(refresh)
            }
        }

    private companion object {
        const val TAB_KEY = "titan_inventory_tab"
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
