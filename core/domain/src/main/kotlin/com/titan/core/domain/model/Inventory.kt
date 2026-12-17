package com.titan.core.domain.model

/**
 * One stored unlock as the inventory reads it: a piece of gear or a habitat the user owns, with
 * where and when it came from. Owned by the user, shared by every titan; what a titan wears is its
 * own loadout.
 *
 * @property key the gear's or the habitat's key; one this build does not know is still returned.
 * @property acquiredAt epoch millis, UTC: when it was first owned.
 * @property origin the [DropEvent.key] that dropped it, or null for one owned before drops
 *   existed (a version 2 milestone unlock).
 * @property seenAt epoch millis, UTC: when the user first opened it in the inventory, or null
 *   while it is new.
 */
data class OwnedItem(
    val key: String,
    val acquiredAt: Long,
    val origin: String?,
    val seenAt: Long?,
)

/** Where an owned piece came from, as its sheet says it. */
sealed interface ItemOrigin {

    /** Owned the moment a titan hatches. */
    data object FromHatch : ItemOrigin

    /** Dropped when the user reached [level]. */
    data class Level(val level: Int) : ItemOrigin

    /** Dropped when the user unlocked the achievement [achievementId]. */
    data class Achievement(val achievementId: String) : ItemOrigin

    /** Earned before drops existed, or from an event this build cannot read: only its date is known. */
    data object Earned : ItemOrigin

    companion object {

        /** The origin a stored [DropEvent.key] names; [Earned] for none or one this build cannot read. */
        fun of(eventKey: String?): ItemOrigin =
            when {
                eventKey == null -> Earned

                eventKey.startsWith(DropEvent.LEVEL_PREFIX) ->
                    eventKey.removePrefix(DropEvent.LEVEL_PREFIX).toIntOrNull()?.let(::Level) ?: Earned

                eventKey.startsWith(DropEvent.ACHIEVEMENT_PREFIX) ->
                    eventKey.removePrefix(DropEvent.ACHIEVEMENT_PREFIX).takeIf { it.isNotEmpty() }?.let(::Achievement)
                        ?: Earned

                else -> Earned
            }
    }
}

/**
 * One cell of the inventory: a piece of gear or a habitat, owned or not.
 *
 * A piece not owned yet carries nothing about how it is found: the inventory shows it as a
 * silhouette, and the drop is the surprise.
 *
 * @property owned whether the user has it.
 * @property acquiredAt when it was first owned, or null for one owned from hatch or not owned.
 * @property origin where it came from, or null while it is not owned.
 * @property isNew owned, stored, and not opened in the inventory yet.
 * @property active worn by this titan (gear) or shown behind it (habitat).
 */
data class InventoryItem(
    val item: Unlockable,
    val owned: Boolean,
    val acquiredAt: Long?,
    val origin: ItemOrigin?,
    val isNew: Boolean,
    val active: Boolean,
) {
    /** The drop band, or null for a piece owned from hatch. */
    val rarity: Rarity? get() = (item.condition as? UnlockCondition.Drop)?.rarity

    /** The body slot, or null for a habitat. */
    val slot: GearSlot? get() = (item as? Gear)?.slot
}

/** How the bag is ordered. */
enum class InventorySort {

    /** Rarest first: epic, rare, common, then what a titan hatches with. */
    RARITY,

    /** Most recently found first; what a titan hatches with after every drop. */
    RECENT,
}

/**
 * How much of a part of the collection is owned: "Head 3/6".
 *
 * @property slot the body slot, or null for the whole bag.
 */
data class CollectionCount(
    val slot: GearSlot?,
    val owned: Int,
    val total: Int,
)
