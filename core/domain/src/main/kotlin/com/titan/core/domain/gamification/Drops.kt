package com.titan.core.domain.gamification

import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.Rarity
import com.titan.core.domain.model.UnlockCondition
import com.titan.core.domain.model.Unlockable
import com.titan.core.domain.model.UnlockedAchievement
import kotlin.random.Random

/**
 * What a level-up or an achievement drops: gear or a habitat, at random, the same every time.
 *
 * ### The roll
 *
 * One roll per [DropEvent], seeded by the event's own key ([seedOf]) and nothing else, so the
 * same event with the same things owned always drops the same thing. It drops something one time
 * in [DROP_ONE_IN]. When it does, it draws among the droppables the user does not own yet, each
 * weighted by its [com.titan.core.domain.model.Rarity]: a common piece is six times as likely as
 * an epic one. Once everything is owned, no event drops anything.
 *
 * ### Once per event
 *
 * The roll is pure; what makes it happen once is the store, which keeps a claim per event key and
 * rolls an event it has not claimed (`UnlockRepository.claimDrop`). A replayed session, a re-run
 * cascade or a restore that carries the claims rolls nothing a second time.
 */
object Drops {

    /** One event in this many drops something. */
    const val DROP_ONE_IN = 2

    /**
     * The last level that is a drop event. Everything is owned hundreds of levels before it, so no
     * drop is lost; it bounds the events of a restored level no training reaches.
     */
    const val LAST_DROP_LEVEL = 1_000

    /**
     * How often a droppable of each band is picked, against the others still to find. A band not
     * listed is never picked; no titan drop uses one.
     */
    val WEIGHTS: Map<Rarity, Int> = mapOf(Rarity.COMMON to 6, Rarity.RARE to 3, Rarity.EPIC to 1)

    /** Every droppable, in catalogue order: what is not owned from hatch. */
    val DROPPABLE: List<Unlockable> = Unlocks.ALL.filter { it.condition is UnlockCondition.Drop }

    /** What [event] drops when [owned] is held, or null for nothing. */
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
     * Every event the user has reached at [level] holding [achievements], in the order they are
     * rolled: the levels upwards from the second to [LAST_DROP_LEVEL] at most, then the achievements
     * oldest first. The order only matters for events not yet claimed, which a catch-up rolls one
     * after another.
     */
    fun eventsReached(
        level: Int,
        achievements: List<UnlockedAchievement>,
    ): List<DropEvent> =
        (XpCalculator.FIRST_LEVEL + 1..minOf(level, LAST_DROP_LEVEL)).map { DropEvent.LevelReached(it) } +
            achievements
                .sortedWith(compareBy({ it.unlockedAt }, { it.achievementId }))
                .map { DropEvent.AchievementUnlocked(it.achievementId) }

    /**
     * The seed of [event]'s roll: FNV-1a over its key's UTF-16 units. Spelled out rather than
     * `hashCode`, so the seed is this file's to keep.
     */
    fun seedOf(event: DropEvent): Long =
        event.key.fold(FNV_OFFSET) { hash, char -> (hash xor char.code.toLong()) * FNV_PRIME }

    private fun weightOf(unlockable: Unlockable): Int =
        WEIGHTS[(unlockable.condition as UnlockCondition.Drop).rarity] ?: 0

    private const val FNV_OFFSET = -3750763034362895579L
    private const val FNV_PRIME = 1099511628211L
}
