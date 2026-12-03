package com.titan.feature.titan.tab

import com.titan.core.domain.gamification.PetNicknameResult
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.FeedEffect
import com.titan.core.domain.model.GearEntry
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.TitanActivity
import com.titan.core.domain.model.TitanPlace
import com.titan.core.domain.model.TitanVital
import com.titan.core.domain.model.TitanVitals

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
     * The active titan.
     *
     * @property name the nickname, or null to show the species' name.
     * @property minutesLeft how long the current activity has to run, or null when it ends on a
     *   condition (rest) or is nearly over.
     * @property alert the one vital to flag, if any.
     * @property lastEffect what the last feed did, shown as a chip until the next action.
     * @property place where to draw the titan: where its activity happens, else its home.
     * @property home the place the user made its home, if any.
     * @property places every place, owned or not.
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
        val minutesLeft: Int?,
        val vitals: TitanVitals,
        val alert: TitanVital?,
        val head: String?,
        val face: String?,
        val tab: SuppliesTab,
        val pantry: List<PantryEntry>,
        val gear: List<GearEntry>,
        val places: List<Pair<TitanPlace, Boolean>>,
        val place: TitanPlace? = null,
        val home: TitanPlace? = null,
        val lastEffect: FeedEffect? = null,
        val rename: RenameState? = null,
        val eggs: List<CollectedItem> = emptyList(),
        val hatching: Boolean = false,
        val choice: KeepChoice? = null,
        val releasing: Boolean = false,
    ) : TitanTabUiState

    /**
     * A titan as the keep-one choice shows it.
     *
     * @property name the nickname, or null to show the species' name.
     * @property head the gear key worn on the head, if any; a newcomer wears nothing.
     */
    data class TitanCard(
        val petId: Long,
        val speciesId: String,
        val name: String?,
        val level: Int,
        val head: String? = null,
        val face: String? = null,
    )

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
    data class Choose(val activity: TitanActivity) : TitanTabEvent
    data class SelectTab(val tab: SuppliesTab) : TitanTabEvent
    data class Feed(val foodId: String) : TitanTabEvent
    data class ToggleGear(val gearKey: String) : TitanTabEvent

    /** Makes a place home, or, tapped on the current home, leaves it. */
    data class ToggleHome(val placeKey: String) : TitanTabEvent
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
}
