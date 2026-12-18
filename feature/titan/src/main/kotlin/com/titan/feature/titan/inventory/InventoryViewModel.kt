package com.titan.feature.titan.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.InventoryBag
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.Unlocks
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.GearSlot
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.InventoryItem
import com.titan.core.domain.model.InventorySort
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.SeeItemUseCase
import com.titan.core.domain.usecase.WearGearUseCase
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
 * The inventory: the active titan dressed at the top, and the bag of gear and backdrops the user
 * owns below, with the food it eats.
 *
 * What is owned is the user's, shared by every titan; what is worn and shown is this titan's. The
 * bag's filtering, counting, sorting and "new" come from [InventoryBag]; this only wires the stores
 * to it. The tab, the filter, the sort and the opened piece survive process death through
 * [SavedStateHandle], and a piece named by the route (`item`, from a drop reveal) opens on arrival.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("LongParameterList")
class InventoryViewModel @Inject constructor(
    private val petRepository: PetRepository,
    private val titanLifeRepository: TitanLifeRepository,
    private val pantryRepository: PantryRepository,
    private val unlockRepository: UnlockRepository,
    private val loadoutRepository: LoadoutRepository,
    private val feed: FeedUseCase,
    private val wearGear: WearGearUseCase,
    private val chooseBackdrop: ChooseBackdropUseCase,
    private val seeItem: SeeItemUseCase,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** How often the open screen re-reads the titan, so fuel moves without anything being written. */
    internal var refresh: Duration = 30.seconds

    init {
        openRouteItem()
    }

    private val selection: Flow<Selection> =
        combine(
            savedStateHandle.getStateFlow(TAB_KEY, InventoryTab.GEAR.name),
            savedStateHandle.getStateFlow<String?>(SLOT_KEY, null),
            savedStateHandle.getStateFlow(SORT_KEY, InventorySort.RARITY.name),
            savedStateHandle.getStateFlow<String?>(SHEET_KEY, null),
        ) { tab, slot, sort, sheet ->
            Selection(
                tab = InventoryTab.valueOf(tab),
                slot = GearSlot.entries.firstOrNull { it.key == slot },
                sort = InventorySort.valueOf(sort),
                sheet = sheet,
            )
        }

    val uiState: StateFlow<InventoryUiState> =
        petRepository.observeActive()
            .flatMapLatest { pet -> if (pet == null) flowOf(InventoryUiState.NoTitan) else ready(pet) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), InventoryUiState.Loading)

    fun onEvent(event: InventoryEvent) {
        when (event) {
            is InventoryEvent.SelectTab -> savedStateHandle[TAB_KEY] = event.tab.name

            is InventoryEvent.SelectSlot -> {
                savedStateHandle[TAB_KEY] = InventoryTab.GEAR.name
                savedStateHandle[SLOT_KEY] = event.slot?.key
            }

            is InventoryEvent.SelectSort -> savedStateHandle[SORT_KEY] = event.sort.name

            is InventoryEvent.Open -> open(event.key)

            InventoryEvent.CloseSheet -> savedStateHandle[SHEET_KEY] = null

            is InventoryEvent.Equip -> {
                // Closed first, so the swap plays on the dressed titan rather than under the sheet.
                savedStateHandle[SHEET_KEY] = null
                act { petId ->
                    when (val item = Unlocks.byKey(event.key)) {
                        is Gear -> wearGear.wear(petId, item.key)
                        is Habitat -> chooseBackdrop(petId, item.key)
                        else -> Unit
                    }
                }
            }

            is InventoryEvent.Remove -> {
                savedStateHandle[SHEET_KEY] = null
                act { petId ->
                    when (Unlocks.byKey(event.key)) {
                        is Gear -> wearGear.takeOff(petId, event.key)

                        is Habitat -> {
                            val shown = loadoutRepository.observeBackdrop(petId).first()
                            if (shown == event.key) chooseBackdrop.clear(petId)
                        }

                        else -> Unit
                    }
                }
            }

            is InventoryEvent.Feed -> act { petId -> feed(petId, event.foodId) }
        }
    }

    private fun open(key: String) {
        savedStateHandle[SHEET_KEY] = key
        viewModelScope.launch { seeItem(key) }
    }

    /** The piece a drop reveal sent the user here to see, opened once, on its own tab. */
    private fun openRouteItem() {
        val key = savedStateHandle.get<String>(ROUTE_ITEM_KEY) ?: return
        if (savedStateHandle.get<Boolean>(ROUTE_ITEM_OPENED_KEY) == true) return
        savedStateHandle[ROUTE_ITEM_OPENED_KEY] = true
        val item = Unlocks.byKey(key) ?: return
        savedStateHandle[TAB_KEY] = (if (item is Habitat) InventoryTab.BACKDROPS else InventoryTab.GEAR).name
        open(key)
    }

    private fun act(block: suspend (petId: Long) -> Unit) {
        viewModelScope.launch {
            val pet = petRepository.observeActive().first() ?: return@launch
            block(pet.id)
        }
    }

    private fun ready(pet: Pet): Flow<InventoryUiState> {
        val life = ticker().flatMapLatest { titanLifeRepository.observe(pet.id) }.filterNotNull()
        return combine(
            life,
            pantryRepository.observePantry(),
            unlockRepository.observeOwned(),
            combine(loadoutRepository.observeLoadout(pet.id), loadoutRepository.observeBackdrop(pet.id), ::Pair),
            selection,
        ) { titan, pantry, owned, (loadout, backdrop), selection ->
            val gear = InventoryBag.gear(owned, loadout)
            val habitats = InventoryBag.habitats(owned, backdrop)
            InventoryUiState.Ready(
                name = pet.nickname,
                speciesId = pet.speciesId,
                activity = titan.activity,
                habitat = backdrop,
                worn = Gear.wornIn(loadout).map { it.key },
                wornBySlot = InventoryBag.wornBySlot(loadout),
                fuel = titan.fuel,
                fuelLow = TitanFuel.isLow(titan.fuel),
                tab = selection.tab,
                slot = selection.slot,
                sort = selection.sort,
                counts = InventoryBag.counts(gear),
                bag = when (selection.tab) {
                    InventoryTab.GEAR -> InventoryBag.sort(InventoryBag.filter(gear, selection.slot), selection.sort)
                    InventoryTab.BACKDROPS -> InventoryBag.sort(habitats, selection.sort)
                    InventoryTab.FOOD -> emptyList()
                },
                pantry = pantry.sortedByDescending { it.count > 0 },
                sheet = selection.sheet?.let { key -> sheetOf(key, gear + habitats, loadout, backdrop) },
                form = PetEvolution.formOf(pet),
                steadfast = pet.steadfast,
            )
        }
    }

    private fun sheetOf(
        key: String,
        items: List<InventoryItem>,
        loadout: Map<String, String>,
        backdrop: String?,
    ): PieceSheet? {
        val item = items.firstOrNull { it.item.key == key } ?: return null
        return when (val piece = item.item) {
            is Gear -> PieceSheet(
                item = item,
                previewWorn = Gear.wornIn(InventoryBag.wearing(loadout, piece)).map { it.key },
                previewHabitat = backdrop,
            )

            else -> PieceSheet(item = item, previewWorn = Gear.wornIn(loadout).map { it.key }, previewHabitat = key)
        }
    }

    private fun ticker(): Flow<Unit> =
        flow {
            while (true) {
                emit(Unit)
                delay(refresh)
            }
        }

    private data class Selection(
        val tab: InventoryTab,
        val slot: GearSlot?,
        val sort: InventorySort,
        val sheet: String?,
    )

    internal companion object {
        /** The route's argument: the piece a drop reveal opens the inventory on. */
        const val ROUTE_ITEM_KEY = "item"
        const val TAB_KEY = "titan_inventory_tab"
        const val SLOT_KEY = "titan_inventory_slot"
        const val SORT_KEY = "titan_inventory_sort"
        const val SHEET_KEY = "titan_inventory_sheet"
        const val ROUTE_ITEM_OPENED_KEY = "titan_inventory_route_item_opened"
        private const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
