package com.titan.core.domain.model

/**
 * How something the titan can have is obtained: owned the moment a titan hatches, or found in a
 * drop. Data, so a piece of gear or a habitat names its own way in and a screen can say it.
 */
sealed interface UnlockCondition {

    /** Owned the moment a titan hatches. Never stored: it is always owned. */
    data object FromHatch : UnlockCondition

    /**
     * Found in a drop, at [rarity] — the collectibles' bands, of which titan drops use common,
     * rare and epic, weighted in `Drops.WEIGHTS`: rolled when the user levels up or unlocks an achievement
     * (`Drops`). Owned once dropped, and stored then.
     */
    data class Drop(val rarity: Rarity) : UnlockCondition
}

/** Something the titan can have: a [key] stored once owned, and the [condition] that owns it. */
interface Unlockable {
    val key: String
    val condition: UnlockCondition

    /** Whether this is owned, given the unlock keys stored. */
    fun isOwned(unlocked: Set<String>): Boolean = condition == UnlockCondition.FromHatch || key in unlocked
}

/**
 * What a level-up or an achievement can drop. Each one rolls **once**: its [key] is the claim the
 * store keeps, so a replayed session, a re-run cascade or a restore never rolls it again.
 */
sealed interface DropEvent {

    /** The stable id the claim is stored under, and the seed of the roll. */
    val key: String

    /** The user reached [level]. */
    data class LevelReached(val level: Int) : DropEvent {
        override val key: String get() = "$LEVEL_PREFIX$level"
    }

    /** The user unlocked the achievement [achievementId]. */
    data class AchievementUnlocked(val achievementId: String) : DropEvent {
        override val key: String get() = "$ACHIEVEMENT_PREFIX$achievementId"
    }

    companion object {
        const val LEVEL_PREFIX = "level:"
        const val ACHIEVEMENT_PREFIX = "achievement:"
    }
}

/**
 * A drop the user has not been shown yet: what the reveal plays, oldest first.
 *
 * @property eventKey the [DropEvent.key] it came from, which marks it seen.
 * @property itemKey the gear or habitat it dropped.
 * @property droppedAt when it was rolled, epoch millis UTC.
 */
data class UnseenDrop(
    val eventKey: String,
    val itemKey: String,
    val droppedAt: Long,
)
