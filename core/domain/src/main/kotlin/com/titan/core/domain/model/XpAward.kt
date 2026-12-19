package com.titan.core.domain.model

/**
 * What one [XpEvent] was worth, and where it left the user.
 *
 * @property awarded the points this event was worth, per [com.titan.core.domain.gamification.XpCalculator.xpFor].
 * @property totalXp the user's lifetime total after [awarded] was added.
 * @property previousLevel the level held before this event.
 * @property level the level held after it.
 */
data class XpAward(
    val awarded: Int,
    val totalXp: Long,
    val previousLevel: Int,
    val level: Int,
) {

    /** Whether this event crossed a level threshold. */
    val leveledUp: Boolean get() = level > previousLevel
}
