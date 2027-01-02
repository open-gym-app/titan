package com.titan.core.domain.gamification

import com.titan.core.domain.model.XpEvent
import kotlin.math.pow
import kotlin.math.roundToLong
import kotlin.math.sqrt

/** What each [XpEvent] is worth, and what a lifetime total means as a level. */
object XpCalculator {

    /** Points for one logged set. */
    const val XP_PER_SET = 5

    /** Points for finishing a session. */
    const val XP_PER_SESSION = 50

    /** Points for one broken personal record. */
    const val XP_PER_PR = 10

    /** Points for one unlocked achievement. */
    const val XP_PER_ACHIEVEMENT = 100

    /** What level 2 costs, and the scale of the whole curve: level *n* costs this times `(n − 1)^1.5`. */
    const val LEVEL_CURVE_BASE = 60

    /** The level a user starts at, holding no XP at all. */
    const val FIRST_LEVEL = 1

    /** The largest lifetime total the curve is asked about: 10^15 points. */
    const val MAX_TOTAL_XP: Long = 1_000_000_000_000_000L

    /** The level [MAX_TOTAL_XP] buys. */
    val MAX_LEVEL: Int = levelForTotalXp(MAX_TOTAL_XP)

    /** What [event] is worth. */
    fun xpFor(event: XpEvent): Int =
        when (event) {
            XpEvent.SetLogged -> XP_PER_SET
            XpEvent.SessionFinished -> XP_PER_SESSION
            is XpEvent.PrBroken -> XP_PER_PR
            is XpEvent.AchievementUnlocked -> XP_PER_ACHIEVEMENT
            is XpEvent.QuestCompleted -> event.xp
        }

    /**
     * The level a lifetime total of [totalXp] points buys: the highest level whose [xpRequiredForLevel] is at most
     * [totalXp].
     *
     * Proof: `gamification/level-inverts-the-curve`.
     *
     * @throws IllegalArgumentException if [totalXp] is negative.
     */
    fun levelForTotalXp(totalXp: Long): Int {
        require(totalXp >= 0) { "totalXp cannot be negative, was $totalXp" }
        var level = FIRST_LEVEL + (totalXp.toDouble() / LEVEL_CURVE_BASE).pow(1 / LEVEL_CURVE_EXPONENT).toInt()
        while (level > FIRST_LEVEL && xpRequiredForLevel(level) > totalXp) level--
        while (xpRequiredForLevel(level + 1) <= totalXp) level++
        return level
    }

    /**
     * The lifetime total needed to reach [level].
     *
     * @throws IllegalArgumentException if [level] is below [FIRST_LEVEL], which no user is.
     */
    fun xpRequiredForLevel(level: Int): Long {
        require(level >= FIRST_LEVEL) { "level cannot be below $FIRST_LEVEL, was $level" }
        val steps = (level - FIRST_LEVEL).toDouble()
        return (LEVEL_CURVE_BASE * steps * sqrt(steps)).roundToLong()
    }

    /**
     * What [level] costs on its own.
     *
     * @throws IllegalArgumentException if [level] is below [FIRST_LEVEL].
     */
    fun xpToNextLevel(level: Int): Int = (xpRequiredForLevel(level + 1) - xpRequiredForLevel(level)).toInt()

    /** The `1.5` of the curve, for the inverse; [xpRequiredForLevel] spells it as `n·√n`. */
    private const val LEVEL_CURVE_EXPONENT = 1.5
}
