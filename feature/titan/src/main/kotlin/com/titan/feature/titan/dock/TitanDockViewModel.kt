package com.titan.feature.titan.dock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.titan.core.domain.gamification.PetEvolution
import com.titan.core.domain.gamification.level
import com.titan.core.domain.model.Gear
import com.titan.core.domain.model.Pet
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanFuel
import com.titan.core.domain.repository.LoadoutRepository
import com.titan.core.domain.repository.PetRepository
import com.titan.core.domain.repository.TitanLifeRepository
import com.titan.core.ui.component.titan.TitanLook
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/** What the dock draws: nothing without a titan, else the active titan as of now. */
sealed interface TitanDockUiState {

    /** No titan, or none read yet: the dock is not drawn, and the tabs are as they were before titans. */
    data object Hidden : TitanDockUiState

    /**
     * @property name the nickname, or null to show the form's name.
     * @property form the form the titan has taken, or null for a species this build cannot draw.
     * @property steadfast whether its titan form wears the steadfast trim.
     * @property evolution a form it has taken that the user has not been shown yet.
     * @property evolvedFrom the form the user last saw it as, which [evolution] grew from.
     * @property habitat the key of the habitat chosen as its backdrop, drawn behind it, or null for
     *   the plain strip.
     * @property gear the keys of the gear it wears, one per body slot.
     * @property hungry whether its fuel is low enough to say so.
     */
    data class Shown(
        val petId: Long,
        val speciesId: String,
        val name: String?,
        val level: Int,
        val activity: TitanActivity,
        val habitat: String?,
        val fuel: Int,
        val hungry: Boolean,
        val gear: List<String>,
        val form: PetForm? = null,
        val steadfast: Boolean = false,
        val evolution: PetForm? = null,
        val evolvedFrom: PetForm? = null,
    ) : TitanDockUiState {
        /** How it is drawn: in its form, its gear and its trim. */
        val look: TitanLook get() = TitanLook(form, gear, steadfast)
    }
}

/**
 * The scaffold's view of the active titan, for the dock above the bottom bar.
 *
 * Reads, and writes one thing: that the user has seen a form the titan evolved into, which the
 * dock announces on whichever tab the user is on — the next time the app opens, for a titan that
 * evolved at launch. The titan lives on its own, and the dock re-reads it on a timer so it
 * changes activity while the user is on another tab.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class TitanDockViewModel @Inject constructor(
    private val petRepository: PetRepository,
    private val titanLifeRepository: TitanLifeRepository,
    private val loadoutRepository: LoadoutRepository,
) : ViewModel() {

    /** How often the dock re-reads the titan. */
    internal var refresh: Duration = 30.seconds

    val uiState: StateFlow<TitanDockUiState> =
        petRepository.observeActive()
            .flatMapLatest { pet -> if (pet == null) flowOf(TitanDockUiState.Hidden) else shown(pet) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), TitanDockUiState.Hidden)

    /** Marks [form] seen on the active titan, so it is announced once. */
    fun onEvolutionSeen(form: PetForm) {
        viewModelScope.launch {
            val pet = (uiState.value as? TitanDockUiState.Shown)?.petId ?: return@launch
            petRepository.markFormSeen(pet, form.key)
        }
    }

    private fun shown(pet: Pet): Flow<TitanDockUiState> {
        val life = ticker().flatMapLatest { titanLifeRepository.observe(pet.id) }.filterNotNull()
        return combine(
            life,
            loadoutRepository.observeLoadout(pet.id),
            loadoutRepository.observeBackdrop(pet.id),
        ) { titan, loadout, backdrop ->
            TitanDockUiState.Shown(
                petId = pet.id,
                speciesId = pet.speciesId,
                name = pet.nickname,
                level = pet.level,
                activity = titan.activity,
                habitat = backdrop,
                fuel = titan.fuel,
                hungry = TitanFuel.isLow(titan.fuel),
                gear = Gear.wornIn(loadout).map { it.key },
                form = PetEvolution.formOf(pet),
                steadfast = pet.steadfast,
                evolution = PetEvolution.revealOf(pet),
                evolvedFrom = PetEvolution.lastSeenOf(pet),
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
        const val STOP_TIMEOUT_MILLIS = 5_000L
    }
}
