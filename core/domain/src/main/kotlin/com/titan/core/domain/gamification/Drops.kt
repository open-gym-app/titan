package com.titan.core.domain.gamification

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.Unlockable
import com.titan.core.domain.model.UnlockedAchievement
import kotlin.random.Random

/** What a level-up or an achievement drops: gear or a habitat, at random, the same every time. */
object Drops {

    /** One event in this many drops something. */
    const val DROP_ONE_IN = 2

    /** The last level that is a drop event. */
    const val LAST_DROP_LEVEL = 1_000

    /** How often a droppable of each band is picked, against the others still to find. */
    val WEIGHTS: Map<Rarity, Int> = mapOf(Rarity.COMMON to 6, Rarity.RARE to 3, Rarity.EPIC to 1)

    /** Every droppable, in catalogue order: what is not owned from hatch. */
    val DROPPABLE: List<Unlockable> = Unlocks.ALL.filter { it.condition is UnlockCondition.Drop }

    /**
     * What [event] drops when [owned] is held, or null for nothing.
     *
     * Proof: `gamification/drops-are-new-and-repeatable`.
     */
    fun roll(
        event: DropEvent,
        owned: Set<String>,
    ): Unlockable? {
        val random = Random(seedOf(event))
        if (random.nextInt(DROP_ONE_IN) != 0) return null
        val candidates = DROPPABLE.filter { it.key !in owned }
        if (candidates.isEmpty()) return null
        val total = candidates.sumOf { weightOf(it) }
        if (total == 0) return null
        var ticket = random.nextInt(total)
        return candidates.first { candidate ->
            ticket -= weightOf(candidate)
            ticket < 0
        }
    }

    /**
     * Every event the user has reached at [level] holding [achievements], in the order they are rolled: the levels
     * upwards from the second to [LAST_DROP_LEVEL] at most, then the achievements oldest first.
     */
    fun eventsReached(
        level: Int,
        achievements: List<UnlockedAchievement>,
    ): List<DropEvent> =
        (XpCalculator.FIRST_LEVEL + 1..minOf(level, LAST_DROP_LEVEL)).map { DropEvent.LevelReached(it) } +
            achievements
                .sortedWith(compareBy({ it.unlockedAt }, { it.achievementId }))
                .map { DropEvent.AchievementUnlocked(it.achievementId) }

    /** The seed of [event]'s roll: FNV-1a over its key's UTF-16 units. */
    fun seedOf(event: DropEvent): Long =
        event.key.fold(FNV_OFFSET) { hash, char -> (hash xor char.code.toLong()) * FNV_PRIME }

    private fun weightOf(unlockable: Unlockable): Int =
        WEIGHTS[(unlockable.condition as UnlockCondition.Drop).rarity] ?: 0

    private const val FNV_OFFSET = -3750763034362895579L
    private const val FNV_PRIME = 1099511628211L
}
