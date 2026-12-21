package com.titan.feature.titan.tab

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.PetNickname
import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.gamification.TitanPower
import com.titan.core.domain.gamification.level
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.FeedEffect
import com.titan.core.domain.model.FeedResult
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.Habitat
import com.titan.core.domain.model.HatchResult
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetLean
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.model.TitanLife
import com.titan.core.domain.repository.CollectedItemRepository
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PantryRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.domain.repository.UnlockRepository
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.ChooseBackdropUseCase
import com.titan.core.domain.usecase.DecidePetEvolutionUseCase
import com.titan.core.domain.usecase.FeedUseCase
import com.titan.core.domain.usecase.HatchEggUseCase
import com.titan.core.domain.usecase.SwitchActiveTitanUseCase
import com.titan.core.domain.usecase.WearGearUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * The Titan tab: the active titan living its life — what it is doing, what it did, its fuel — and
 * its supplies; or, with no titan yet, the eggs waiting to hatch.
 *
 * The titan picks its own activities: its life is simulated up to now by its store on every read,
 * and the tab re-reads it every [refresh] so the screen moves while it is open, as well as
 * whenever anything is written. The user feeds it and dresses it, and nothing else.
 *
 * The selected supplies tab, an open rename and the offer to make a newly hatched titan the active
 * one survive process death through [SavedStateHandle]. Hatching never asks the user to give a
 * titan up: every titan hatched joins the roster, and only the first is made active unasked.
 * Choosing among them, and letting one go, is the roster's.
 *
 * The titan is drawn in the form it has taken ([PetEvolution.formOf]), read from what is stored.
 * From level 20 until it branches the tab shows which way its training leans, read once each time
 * the pet changes; a form the user has not been shown yet is announced, and marked seen once
 * dismissed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
@Suppress("LongParameterList")
class TitanTabViewModel @Inject constructor(
    private val petRepository: PetRepository,
    private val titanLifeRepository: TitanLifeRepository,
    private val pantryRepository: PantryRepository,
    private val unlockRepository: UnlockRepository,
    private val loadoutRepository: LoadoutRepository,
    private val collectedItemRepository: CollectedItemRepository,
    private val feed: FeedUseCase,
    private val hatchEgg: HatchEggUseCase,
    private val switchActive: SwitchActiveTitanUseCase,
    private val wearGear: WearGearUseCase,
    private val chooseBackdrop: ChooseBackdropUseCase,
    private val decideEvolution: DecidePetEvolutionUseCase,
    private val clock: Clock,
    private val savedStateHandle: SavedStateHandle,
) : ViewModel() {

    /** How often the open tab re-reads the titan, so it moves without anything being written. */
    internal var refresh: Duration = 30.seconds

    private val lastEffect = MutableStateFlow<FeedEffect?>(null)
    private val hatching = MutableStateFlow(false)
    private val tab = savedStateHandle.getStateFlow(TAB_KEY, SuppliesTab.FOOD.name)
    private val renameDraft = savedStateHandle.getStateFlow<String?>(RENAME_KEY, null)
    private val renameRefusal = MutableStateFlow<PetNicknameResult?>(null)
    private val offered = savedStateHandle.getStateFlow<Long?>(OFFER_KEY, null)

    val uiState: StateFlow<TitanTabUiState> =
        petRepository.observeActive()
            .flatMapLatest { pet -> if (pet == null) noTitan() else titan(pet) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TitanTabUiState.Loading)

    fun onEvent(event: TitanTabEvent) {
        when (event) {
            is TitanTabEvent.SelectTab -> savedStateHandle[TAB_KEY] = event.tab.name

            is TitanTabEvent.Feed -> act { petId ->
                val result = feed(petId, event.foodId)
                lastEffect.value = (result as? FeedResult.Fed)?.effect
            }

            is TitanTabEvent.ToggleGear -> act { petId ->
                val worn = loadoutRepository.observeLoadout(petId).first().containsValue(event.gearKey)
                if (worn) wearGear.takeOff(petId, event.gearKey) else wearGear.wear(petId, event.gearKey)
            }

            is TitanTabEvent.ToggleBackdrop -> act { petId ->
                val shown = loadoutRepository.observeBackdrop(petId).first() == event.habitatKey
                if (shown) chooseBackdrop.clear(petId) else chooseBackdrop(petId, event.habitatKey)
            }

            is TitanTabEvent.DropSeen -> viewModelScope.launch { unlockRepository.markSeen(listOf(event.eventKey)) }

            is TitanTabEvent.DropsSkipped -> viewModelScope.launch { unlockRepository.markSeen(event.eventKeys) }

            is TitanTabEvent.Hatch -> viewModelScope.launch {
                hatching.value = true
                try {
                    // A titan hatched beside the active one joins the roster inactive; the user
                    // is asked once whether it takes over, and nothing is given up either way.
                    val hatched = (hatchEgg(event.collectedItemId) as? HatchResult.Hatched)?.pet
                    if (hatched != null && !hatched.isActive) savedStateHandle[OFFER_KEY] = hatched.id
                } finally {
                    hatching.value = false
                }
            }

            // Synchronous, from what is on screen: an edit typed straight after must not be
            // overwritten by a read that lands late.
            TitanTabEvent.StartRename -> {
                renameRefusal.value = null
                savedStateHandle[RENAME_KEY] = (uiState.value as? TitanTabUiState.Titan)?.name.orEmpty()
            }

            is TitanTabEvent.EditRename -> {
                renameRefusal.value = null
                savedStateHandle[RENAME_KEY] = event.draft
            }

            TitanTabEvent.CancelRename -> closeRename()

            TitanTabEvent.SaveRename -> act { petId -> saveRename(petId) }

            is TitanTabEvent.MakeActive -> {
                savedStateHandle[OFFER_KEY] = null
                viewModelScope.launch { switchActive(event.petId) }
            }

            TitanTabEvent.DismissOffer -> savedStateHandle[OFFER_KEY] = null

            is TitanTabEvent.SeeEvolution -> act { petId -> petRepository.markFormSeen(petId, event.form.key) }
        }
    }

    private suspend fun saveRename(petId: Long) {
        val draft = renameDraft.value ?: return
        when (val checked = PetNickname.validate(draft)) {
            is PetNicknameResult.Valid -> {
                petRepository.rename(petId, checked.nickname)
                closeRename()
            }

            // An empty name is not a refusal: it goes back to the species' own.
            PetNicknameResult.Blank -> {
                petRepository.rename(petId, null)
                closeRename()
            }

            else -> renameRefusal.value = checked
        }
    }

    private fun closeRename() {
        renameRefusal.value = null
        savedStateHandle[RENAME_KEY] = null
    }

    private fun act(block: suspend (petId: Long) -> Unit) {
        viewModelScope.launch {
            val pet = petRepository.observeActive().first() ?: return@launch
            block(pet.id)
        }
    }

    private fun noTitan(): Flow<TitanTabUiState> =
        combine(collectedItemRepository.observeUnhatchedEggs(), hatching) { eggs, busy ->
            TitanTabUiState.NoTitan(eggs = eggs, hatching = busy)
        }

    private fun titan(pet: Pet): Flow<TitanTabUiState> {
        val life = ticker().flatMapLatest { titanLifeRepository.observe(pet.id) }.filterNotNull()
        val supplies = combine(
            pantryRepository.observePantry(),
            unlockRepository.observeUnlocked(),
            loadoutRepository.observeLoadout(pet.id),
            loadoutRepository.observeBackdrop(pet.id),
            ::Supplies,
        )
        val chrome = combine(tab, lastEffect, renameDraft, renameRefusal) { tab, effect, draft, refusal ->
            Chrome(SuppliesTab.valueOf(tab), effect, draft?.let { TitanTabUiState.RenameState(it, refusal) })
        }
        val kin = combine(
            petRepository.observeAll(),
            collectedItemRepository.observeUnhatchedEggs(),
            hatching,
            offered,
        ) { all, eggs, busy, offer ->
            // Read from the store, so an offer for a titan since released, or made active from
            // the roster, is gone without being answered.
            val newcomer = all.firstOrNull { it.id == offer && !it.isActive }
            Kin(eggs, busy, newcomer?.card(), titans = all.size)
        }
        val lean = flow { emit(if (PetEvolution.isLeaning(pet)) leanOf(pet) else null) }
        val news = combine(unlockRepository.observeUnseenDrops(), lean, ::Pair)
        return combine(life, supplies, chrome, kin, news) { titan, supplies, chrome, kin, (drops, leaning) ->
            build(pet, titan, supplies, chrome).copy(
                drops = drops,
                lean = leaning,
                eggs = kin.eggs,
                hatching = kin.hatching,
                offer = kin.newcomer,
                titans = kin.titans,
            )
        }
    }

    private suspend fun leanOf(pet: Pet): PetLean = decideEvolution.lean(pet, clock.nowMillis())

    private fun Pet.card() =
        TitanTabUiState.TitanCard(
            id,
            speciesId,
            nickname,
            level,
            form = PetEvolution.formOf(this),
            steadfast = steadfast,
        )

    @Suppress("LongParameterList")
    private fun build(
        pet: Pet,
        life: TitanLife,
        supplies: Supplies,
        chrome: Chrome,
    ): TitanTabUiState.Titan =
        TitanTabUiState.Titan(
            petId = pet.id,
            speciesId = pet.speciesId,
            name = pet.nickname,
            level = pet.level,
            power = TitanPower.of(pet.level, pet.stats),
            activity = life.activity,
            since = life.since,
            recent = life.recent.take(RECENT_SHOWN),
            fuel = life.fuel,
            hungry = TitanFuel.isLow(life.fuel),
            worn = Gear.wornIn(supplies.loadout).map { it.key },
            habitat = supplies.backdrop,
            tab = chrome.tab,
            pantry = supplies.pantry,
            gear = Gear.entriesFor(supplies.unlocked, supplies.loadout),
            habitats = Habitat.entriesFor(supplies.unlocked, supplies.backdrop),
            // The chip lasts as long as the meal: once the titan is back to its own life, it goes.
            lastEffect = chrome.effect?.takeIf { life.activity == TitanActivity.EAT },
            rename = chrome.rename,
            form = PetEvolution.formOf(pet),
            steadfast = pet.steadfast,
            evolution = PetEvolution.revealOf(pet),
            evolvedFrom = PetEvolution.lastSeenOf(pet),
        )

    private fun ticker(): Flow<Unit> =
        flow {
            while (true) {
                emit(Unit)
                delay(refresh)
            }
        }

    private data class Supplies(
        val pantry: List<PantryEntry>,
        val unlocked: Set<String>,
        val loadout: Map<String, String>,
        val backdrop: String?,
    )

    private data class Kin(
        val eggs: List<CollectedItem>,
        val hatching: Boolean,
        val newcomer: TitanTabUiState.TitanCard?,
        val titans: Int,
    )

    private data class Chrome(
        val tab: SuppliesTab,
        val effect: FeedEffect?,
        val rename: TitanTabUiState.RenameState?,
    )

    private companion object {
        const val TAB_KEY = "titan_supplies_tab"
        const val RENAME_KEY = "titan_rename_draft"
        const val OFFER_KEY = "titan_offer"
        const val STOP_TIMEOUT_MILLIS = 5_000L

        /** How many past bouts the tab lists: enough for a morning, short enough to stay a glance. */
        const val RECENT_SHOWN = 6
    }
}
