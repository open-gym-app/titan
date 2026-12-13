package com.titan.core.domain.model

/**
 * Where on the titan a piece of gear is worn. One piece per slot.
 *
 * The canvas draws the head and the face, and [HABITAT] — the place the titan carries with it,
 * drawn behind it. The other slots hold the pieces it lists without drawing them, so they are
 * named here and drawn once the art has them.
 *
 * @property key the stable id a loadout row stores. Pinned by a test; not validated on restore.
 */
enum class GearSlot(val key: String) {
    HEAD("head"),
    FACE("face"),
    HANDS("hands"),
    NECK("neck"),
    BACK("back"),
    CHEST("chest"),

    /**
     * The habitat the titan carries: the backdrop it is drawn against, whatever it is doing. The
     * slot a titan's home was stored in before habitats were gear was `home`; schema 3 renamed it.
     */
    HABITAT("habitat"),
}

/**
 * One piece of gear. **Gear is cosmetic**: it changes how the titan looks, never how strong it
 * is — neither power, fuel nor what the titan picks to do reads it.
 *
 * Owned from hatch, or unlocked by the user's training, through the [Unlockable] contract and
 * its one table. **The habitats are gear** in the [GearSlot.HABITAT] slot: the four owned from
 * hatch and the four training opens. Their keys are the ones the places had before they were
 * gear, so an unlock earned then is owned now without a write.
 *
 * @property key the stable id the loadout and the unlock table store, and the string-resource key.
 */
enum class Gear(
    override val key: String,
    val slot: GearSlot,
    override val condition: UnlockCondition,
) : Unlockable {
    HEADBAND("headband", GearSlot.HEAD, UnlockCondition.FromHatch),
    SHADES("shades", GearSlot.FACE, UnlockCondition.FromHatch),
    CROWN("crown", GearSlot.HEAD, UnlockCondition.FromHatch),
    CHALK("chalk", GearSlot.HANDS, UnlockCondition.Level(level = 20)),
    CAP("cap", GearSlot.HEAD, UnlockCondition.DistanceKm(kilometres = 100)),
    CAPE("cape", GearSlot.BACK, UnlockCondition.Level(level = 40)),
    SCARF("scarf", GearSlot.NECK, UnlockCondition.SparsWon(count = 10)),
    MEDAL("medal", GearSlot.CHEST, UnlockCondition.Level(level = 100)),
    TRACK("track", GearSlot.HABITAT, UnlockCondition.FromHatch),
    RACK("rack", GearSlot.HABITAT, UnlockCondition.FromHatch),
    POOL("pool", GearSlot.HABITAT, UnlockCondition.FromHatch),
    RING("ring", GearSlot.HABITAT, UnlockCondition.FromHatch),
    SAUNA("sauna", GearSlot.HABITAT, UnlockCondition.StreakWeeks(weeks = 8)),
    TRAIL("trail", GearSlot.HABITAT, UnlockCondition.DistanceKm(kilometres = 100)),
    DOJO("dojo", GearSlot.HABITAT, UnlockCondition.SparsWon(count = 10)),

    /** "Legend rank": the user's `LevelTitles.LEGEND`, from level 100. */
    SUMMIT("summit", GearSlot.HABITAT, UnlockCondition.Level(level = 100)),
    ;

    /** Whether this is owned, given the unlock keys stored. */
    fun isOwned(unlocked: Set<String>): Boolean = condition == UnlockCondition.FromHatch || key in unlocked

    companion object {

        /** The gear [key] names, or null for one this build does not know. */
        fun byKey(key: String): Gear? = entries.firstOrNull { it.key == key }

        /**
         * Every piece in [slots], as the supplies list it for a pet wearing [loadout] with
         * [unlocked] stored: owned first, each half in catalogue order.
         */
        fun entriesIn(
            slots: Set<GearSlot>,
            unlocked: Set<String>,
            loadout: Map<String, String>,
        ): List<GearEntry> =
            entries
                .filter { it.slot in slots }
                .map { GearEntry(it, owned = it.isOwned(unlocked), worn = loadout[it.slot.key] == it.key) }
                .sortedByDescending { it.owned }

        /** The slots a titan wears on itself: every one but [GearSlot.HABITAT]. */
        val WORN_ON_BODY: Set<GearSlot> = GearSlot.entries.toSet() - GearSlot.HABITAT
    }
}

/**
 * One piece of gear as the supplies grid and the inventory draw it.
 *
 * @property owned whether the user has it; a locked one shows what it needs ([Gear.condition]).
 * @property worn whether this pet has it on.
 */
data class GearEntry(
    val gear: Gear,
    val owned: Boolean,
    val worn: Boolean,
)

/** The answer to putting a piece of gear on. Every answer is returned, none thrown. */
sealed interface WearResult {

    /** On, in its slot, replacing whatever was there ([replaced], if anything). */
    data class Worn(val replaced: Gear?) : WearResult

    /** Not owned yet: it unlocks on [needs]. */
    data class Locked(val needs: UnlockCondition) : WearResult

    /** There is no such gear. */
    data object NotGear : WearResult

    /** There is no such pet. */
    data object NotFound : WearResult
}
