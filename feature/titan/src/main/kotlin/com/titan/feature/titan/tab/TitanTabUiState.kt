package com.titan.feature.titan.tab

import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.FeedEffect
import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.HabitatEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.PetForm
import com.titan.core.domain.model.PetLean
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanBout
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.ui.component.titan.TitanLook

/** The three supplies tabs, in the canvas's order. */
enum class SuppliesTab { FOOD, GEAR, HABITAT }

/** What the Titan tab shows. */
sealed interface TitanTabUiState {

    data object Loading : TitanTabUiState

    /**
     * No titan yet: what a titan is, and — when the user holds any — the eggs waiting to hatch.
     */
    data class NoTitan(
        val eggs: List<CollectedItem>,
        val hatching: Boolean = false,
    ) : TitanTabUiState

    /**
     * The active titan, living its life: what it is doing, since when, what it did before, and its
     * fuel. Nothing here is chosen by the user but what it eats, what it wears and what is drawn
     * behind it.
     *
     * @property name the nickname, or null to show the form's name.
     * @property form the form the titan has taken, or null for a species this build cannot draw.
     * @property steadfast whether its titan form wears the steadfast trim.
     * @property lean which way its training leans, from level 20 until it branches; else null.
     * @property evolution a form it has taken that the user has not been shown yet.
     * @property evolvedFrom the form the user last saw it as, which [evolution] grew from.
     * @property since when it started what it is doing, epoch millis UTC.
     * @property recent what it did before that, newest first.
     * @property hungry whether its fuel is low, so it only rests, idles and walks.
     * @property lastEffect what the last feed did, shown as a chip while the titan eats it.
     * @property worn the keys of the gear it wears, one per body slot, drawn on it.
     * @property habitat the key of the habitat chosen as its backdrop, drawn behind it, if any.
     * @property gear every piece of gear, owned first, each with the body slot it goes on.
     * @property habitats every habitat, owned first, the backdrop marked.
     * @property drops the drops not yet revealed, oldest first: the reveal plays the first.
     * @property eggs the eggs waiting to hatch: each one a chance at a rarer titan.
     * @property choice the two titans to choose between after a hatch, until the user keeps one.
     * @property releasing whether "Release" is waiting to be confirmed.
     */
    data class Titan(
        val petId: Long,
        val speciesId: String,
        val name: String?,
        val level: Int,
        val power: Int,
        val activity: TitanActivity,
        val since: Long,
        val recent: List<TitanBout>,
        val fuel: Int,
        val hungry: Boolean,
        val worn: List<String>,
        val habitat: String?,
        val tab: SuppliesTab,
        val pantry: List<PantryEntry>,
        val gear: List<GearEntry>,
        val habitats: List<HabitatEntry>,
        val drops: List<UnseenDrop> = emptyList(),
        val lastEffect: FeedEffect? = null,
        val rename: RenameState? = null,
        val eggs: List<CollectedItem> = emptyList(),
        val hatching: Boolean = false,
        val choice: KeepChoice? = null,
        val releasing: Boolean = false,
        val form: PetForm? = null,
        val steadfast: Boolean = false,
        val lean: PetLean? = null,
        val evolution: PetForm? = null,
        val evolvedFrom: PetForm? = null,
    ) : TitanTabUiState {
        /** How it is drawn, wherever it is: in its form, its gear and its trim. */
        val look: TitanLook get() = TitanLook(form, worn, steadfast)
    }

    /**
     * A titan as the keep-one choice shows it.
     *
     * @property name the nickname, or null to show the form's name.
     * @property gear the keys of the gear it wears; a newcomer wears nothing.
     * @property form the form it has taken, or null for a species this build cannot draw.
     */
    data class TitanCard(
        val petId: Long,
        val speciesId: String,
        val name: String?,
        val level: Int,
        val gear: List<String> = emptyList(),
        val form: PetForm? = null,
        val steadfast: Boolean = false,
    ) {
        /** How it is drawn: in its form, its gear and its trim. */
        val look: TitanLook get() = TitanLook(form, gear, steadfast)
    }

    /**
     * Two titans and one place: the active one and a newcomer just hatched beside it. Read from
     * the store rather than held here, so a choice left open survives process death.
     */
    data class KeepChoice(
        val current: TitanCard,
        val newcomer: TitanCard,
    )

    /**
     * The rename dialog, open.
     *
     * @property refusal why the draft cannot be saved, once the user has tried.
     */
    data class RenameState(
        val draft: String,
        val refusal: PetNicknameResult? = null,
    )
}

/** What the Titan tab can be asked to do. */
sealed interface TitanTabEvent {
    data class SelectTab(val tab: SuppliesTab) : TitanTabEvent
    data class Feed(val foodId: String) : TitanTabEvent

    /** Puts a piece of gear on its body slot, or takes it off when it is worn. */
    data class ToggleGear(val gearKey: String) : TitanTabEvent

    /** Shows the habitat behind the titan, or clears the backdrop when it is the one shown. */
    data class ToggleBackdrop(val habitatKey: String) : TitanTabEvent

    /** The reveal of the drop rolled for [eventKey] has played, or was skipped: it never plays again. */
    data class DropSeen(val eventKey: String) : TitanTabEvent

    /** Every waiting reveal was skipped at once: none of [eventKeys] plays again. */
    data class DropsSkipped(val eventKeys: List<String>) : TitanTabEvent
    data class Hatch(val collectedItemId: Long) : TitanTabEvent
    data object StartRename : TitanTabEvent
    data class EditRename(val draft: String) : TitanTabEvent
    data object SaveRename : TitanTabEvent
    data object CancelRename : TitanTabEvent

    /** Keeps [keep] as the titan and releases [release]. */
    data class Keep(
        val keep: Long,
        val release: Long,
    ) : TitanTabEvent

    data object StartRelease : TitanTabEvent
    data object CancelRelease : TitanTabEvent
    data object ConfirmRelease : TitanTabEvent

    /** The user has seen the form the titan evolved into. */
    data class SeeEvolution(val form: PetForm) : TitanTabEvent
}
