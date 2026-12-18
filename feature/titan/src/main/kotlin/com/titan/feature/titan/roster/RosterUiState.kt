package com.titan.feature.titan.roster

import com.titan.core.domain.model.PetBranch
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.model.TitanFuel
import com.titan.core.ui.component.titan.TitanLook

/** What the roster shows. */
sealed interface RosterUiState {

    data object Loading : RosterUiState

    /**
     * Every titan the user keeps, in the order they hatched, the active one marked.
     *
     * @property releasing the titan whose release is waiting to be confirmed, or null.
     */
    data class Ready(
        val titans: List<RosterTitan>,
        val releasing: RosterTitan? = null,
    ) : RosterUiState
}

/**
 * One titan as the roster lists it: drawn in its own form and its own gear.
 *
 * @property name the nickname, or null to show the form's name.
 * @property form the form it has taken, or null for a species this build cannot draw.
 * @property branch which way it grew, from the adult stage on; null before.
 * @property worn the keys of the gear it wears: its own, not the active titan's.
 * @property fuel its fuel: as it lives for the active titan, as it was paused on for the others.
 * @property active whether it is the one titan that lives and grows from workouts.
 */
data class RosterTitan(
    val petId: Long,
    val speciesId: String,
    val name: String?,
    val level: Int,
    val stage: PetStage,
    val branch: PetBranch?,
    val fuel: Int,
    val active: Boolean,
    val worn: List<String> = emptyList(),
    val form: PetForm? = null,
    val steadfast: Boolean = false,
) {
    /** How it is drawn: in its form, its gear and its trim. */
    val look: TitanLook get() = TitanLook(form, worn, steadfast)

    val hungry: Boolean get() = TitanFuel.isLow(fuel)
}

/** What the roster can be asked to do. */
sealed interface RosterEvent {

    /** Makes [petId] the active titan; the one before it is paused. */
    data class Select(val petId: Long) : RosterEvent

    /** Asks to let [petId] go; nothing happens until it is confirmed. */
    data class StartRelease(val petId: Long) : RosterEvent

    data object CancelRelease : RosterEvent

    data object ConfirmRelease : RosterEvent
}
