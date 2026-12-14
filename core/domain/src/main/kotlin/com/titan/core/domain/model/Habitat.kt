package com.titan.core.domain.model

/**
 * A backdrop drawn behind the titan. **Not gear**: it is not worn and has no slot. Each pet shows
 * one owned habitat, or none, chosen apart from its loadout.
 *
 * Owned from hatch, or found in a drop like gear. The keys are the ones the places had before
 * schema 3, so a place unlocked then is owned now without a write.
 *
 * @property key the stable id the backdrop and the unlock table store, and the string-resource key.
 */
enum class Habitat(
    override val key: String,
    override val condition: UnlockCondition,
) : Unlockable {
    TRACK("track", UnlockCondition.FromHatch),
    RACK("rack", UnlockCondition.FromHatch),
    POOL("pool", UnlockCondition.FromHatch),
    RING("ring", UnlockCondition.FromHatch),
    TRAIL("trail", UnlockCondition.Drop(Rarity.COMMON)),
    SAUNA("sauna", UnlockCondition.Drop(Rarity.RARE)),
    DOJO("dojo", UnlockCondition.Drop(Rarity.RARE)),
    SUMMIT("summit", UnlockCondition.Drop(Rarity.EPIC)),
    ;

    companion object {

        /** The habitat [key] names, or null for one this build does not know. */
        fun byKey(key: String): Habitat? = entries.firstOrNull { it.key == key }

        /**
         * Every habitat, as the supplies list them for a pet showing [backdrop] with [unlocked]
         * stored: owned first, each half in catalogue order.
         */
        fun entriesFor(
            unlocked: Set<String>,
            backdrop: String?,
        ): List<HabitatEntry> =
            entries
                .map { HabitatEntry(it, owned = it.isOwned(unlocked), shown = it.key == backdrop) }
                .sortedByDescending { it.owned }
    }
}

/**
 * One habitat as the supplies grid and the inventory draw it.
 *
 * @property owned whether the user has it; a locked one says how it is found.
 * @property shown whether it is this pet's backdrop.
 */
data class HabitatEntry(
    val habitat: Habitat,
    val owned: Boolean,
    val shown: Boolean,
)

/** The answer to showing a habitat behind a pet. Every answer is returned, none thrown. */
sealed interface BackdropResult {

    /** Shown behind the pet from now on. */
    data object Shown : BackdropResult

    /** Not owned yet: it is found by [needs]. */
    data class Locked(val needs: UnlockCondition) : BackdropResult

    /** There is no such habitat. */
    data object NotHabitat : BackdropResult

    /** There is no such pet. */
    data object NotFound : BackdropResult
}
