package com.titan.core.domain.model

/**
 * The part of the titan a piece of gear is worn on. One piece per slot, and the sprite draws each
 * slot on its own part, in every pose.
 *
 * Version 2 stored a pair of shades under `face` and a medal under `chest`; schema 3 moved them to
 * [EYES] and [NECK].
 *
 * @property key the stable id a loadout row stores. Pinned by a test; not validated on restore.
 */
enum class GearSlot(val key: String) {

    /** On top of the head: a headband, a crown, a cap. */
    HEAD("head"),

    /** Over the eyes: shades. */
    EYES("eyes"),

    /** Round the neck, under the mouth: a scarf, a medal on its ribbon. */
    NECK("neck"),

    /** Behind the body, showing round its edges: a cape. */
    BACK("back"),

    /** On the grips at either side of the body: chalk. */
    HANDS("hands"),
}

/**
 * One piece of gear. **Gear is cosmetic**: it changes how the titan looks, never how strong it
 * is — neither power, fuel nor what the titan picks to do reads it.
 *
 * Owned from hatch, or found in a drop when the user levels up or unlocks an achievement
 * ([com.titan.core.domain.gamification.Drops]). Found pieces are stored in the one unlock table
 * the habitats share, so their keys and the habitats' are one key space.
 *
 * @property key the stable id the loadout and the unlock table store, and the string-resource key.
 */
enum class Gear(
    override val key: String,
    val slot: GearSlot,
    override val condition: UnlockCondition,
) : Unlockable {
    HEADBAND("headband", GearSlot.HEAD, UnlockCondition.FromHatch),
    SHADES("shades", GearSlot.EYES, UnlockCondition.FromHatch),
    CROWN("crown", GearSlot.HEAD, UnlockCondition.FromHatch),
    CAP("cap", GearSlot.HEAD, UnlockCondition.Drop(Rarity.COMMON)),
    SCARF("scarf", GearSlot.NECK, UnlockCondition.Drop(Rarity.COMMON)),
    CHALK("chalk", GearSlot.HANDS, UnlockCondition.Drop(Rarity.COMMON)),
    CAPE("cape", GearSlot.BACK, UnlockCondition.Drop(Rarity.RARE)),
    MEDAL("medal", GearSlot.NECK, UnlockCondition.Drop(Rarity.EPIC)),
    ;

    companion object {

        /** The gear [key] names, or null for one this build does not know. */
        fun byKey(key: String): Gear? = entries.firstOrNull { it.key == key }

        /**
         * Every piece, as the supplies list it for a pet wearing [loadout] with [unlocked]
         * stored: owned first, each half in catalogue order.
         */
        fun entriesFor(
            unlocked: Set<String>,
            loadout: Map<String, String>,
        ): List<GearEntry> =
            entries
                .map { GearEntry(it, owned = it.isOwned(unlocked), worn = loadout[it.slot.key] == it.key) }
                .sortedByDescending { it.owned }

        /** What [loadout] has on, slot by slot, skipping a row this build cannot name or draw. */
        fun wornIn(loadout: Map<String, String>): List<Gear> =
            GearSlot.entries.mapNotNull { slot -> loadout[slot.key]?.let(::byKey)?.takeIf { it.slot == slot } }
    }
}

/**
 * One piece of gear as the supplies grid and the inventory draw it.
 *
 * @property owned whether the user has it; a locked one says how it is found ([Gear.condition]).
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

    /** Not owned yet: it is found by [needs]. */
    data class Locked(val needs: UnlockCondition) : WearResult

    /** There is no such gear. */
    data object NotGear : WearResult

    /** There is no such pet. */
    data object NotFound : WearResult
}
