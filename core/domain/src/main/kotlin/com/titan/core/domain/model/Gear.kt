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

    /** On top of the head: a headband, a crown, a cap, a beanie, a horned helmet, a laurel. */
    HEAD("head"),

    /** Over the eyes: shades, goggles, glasses, an eye patch, a monocle, star shades. */
    EYES("eyes"),

    /** Round the neck, under the mouth: a scarf, a bandana, a whistle, a towel, a chain, a medal. */
    NECK("neck"),

    /** Behind the body, showing round its edges: a backpack, a yoga mat, a cape, wings, a jetpack. */
    BACK("back"),

    /** On the grips at either side of the body: chalk, gloves, wraps, a shaker, a kettlebell. */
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
    // Head.
    HEADBAND("headband", GearSlot.HEAD, UnlockCondition.FromHatch),
    CROWN("crown", GearSlot.HEAD, UnlockCondition.FromHatch),
    CAP("cap", GearSlot.HEAD, UnlockCondition.Drop(Rarity.COMMON)),
    BEANIE("beanie", GearSlot.HEAD, UnlockCondition.Drop(Rarity.COMMON)),
    HELMET("helmet", GearSlot.HEAD, UnlockCondition.Drop(Rarity.RARE)),
    LAUREL("laurel", GearSlot.HEAD, UnlockCondition.Drop(Rarity.EPIC)),

    // Eyes.
    SHADES("shades", GearSlot.EYES, UnlockCondition.FromHatch),
    GOGGLES("goggles", GearSlot.EYES, UnlockCondition.Drop(Rarity.COMMON)),
    GLASSES("glasses", GearSlot.EYES, UnlockCondition.Drop(Rarity.COMMON)),
    EYE_PATCH("eye_patch", GearSlot.EYES, UnlockCondition.Drop(Rarity.RARE)),
    MONOCLE("monocle", GearSlot.EYES, UnlockCondition.Drop(Rarity.RARE)),
    STAR_SHADES("star_shades", GearSlot.EYES, UnlockCondition.Drop(Rarity.EPIC)),

    // Neck.
    SCARF("scarf", GearSlot.NECK, UnlockCondition.Drop(Rarity.COMMON)),
    BANDANA("bandana", GearSlot.NECK, UnlockCondition.Drop(Rarity.COMMON)),
    WHISTLE("whistle", GearSlot.NECK, UnlockCondition.Drop(Rarity.COMMON)),
    TOWEL("towel", GearSlot.NECK, UnlockCondition.Drop(Rarity.RARE)),
    CHAIN("chain", GearSlot.NECK, UnlockCondition.Drop(Rarity.RARE)),
    MEDAL("medal", GearSlot.NECK, UnlockCondition.Drop(Rarity.EPIC)),

    // Back.
    BACKPACK("backpack", GearSlot.BACK, UnlockCondition.Drop(Rarity.COMMON)),
    YOGA_MAT("yoga_mat", GearSlot.BACK, UnlockCondition.Drop(Rarity.COMMON)),
    CAPE("cape", GearSlot.BACK, UnlockCondition.Drop(Rarity.RARE)),
    WINGS("wings", GearSlot.BACK, UnlockCondition.Drop(Rarity.EPIC)),
    JETPACK("jetpack", GearSlot.BACK, UnlockCondition.Drop(Rarity.EPIC)),

    // Hands.
    CHALK("chalk", GearSlot.HANDS, UnlockCondition.Drop(Rarity.COMMON)),
    GLOVES("gloves", GearSlot.HANDS, UnlockCondition.Drop(Rarity.COMMON)),
    WRAPS("wraps", GearSlot.HANDS, UnlockCondition.Drop(Rarity.COMMON)),
    SHAKER("shaker", GearSlot.HANDS, UnlockCondition.Drop(Rarity.RARE)),
    KETTLEBELL("kettlebell", GearSlot.HANDS, UnlockCondition.Drop(Rarity.RARE)),
    BOXING_GLOVES("boxing_gloves", GearSlot.HANDS, UnlockCondition.Drop(Rarity.EPIC)),
    ;

    companion object {

        /** The gear [key] names, or null for one this build does not know. */
        fun byKey(key: String): Gear? = entries.firstOrNull { it.key == key }

        /**
         * Every piece, as the supplies list it for a pet wearing [loadout] with [unlocked]
         * stored: slot by slot, owned first within a slot, each half in catalogue order.
         */
        fun entriesFor(
            unlocked: Set<String>,
            loadout: Map<String, String>,
        ): List<GearEntry> =
            entries
                .map { GearEntry(it, owned = it.isOwned(unlocked), worn = loadout[it.slot.key] == it.key) }
                .sortedWith(compareBy({ it.gear.slot.ordinal }, { !it.owned }))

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
