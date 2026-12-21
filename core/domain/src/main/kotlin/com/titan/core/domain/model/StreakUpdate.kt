package com.titan.core.domain.model

/**
 * A streak as it stands after one finished session was applied to it.
 *
 * @property result what the session did to the streak.
 * @property state the whole of the streak state after it.
 */
data class StreakUpdate(
    val result: StreakResult,
    val state: StreakState,
) {

    /** The streak held after the session, in weeks that met the goal. */
    val weeks: Int get() = state.currentStreak

    /** What is left of this month's protection allowance. */
    val protectionsRemaining: Int get() = state.protection.remaining

    /** Whether this session's break was paid for out of the allowance. */
    val protectionConsumed: Boolean get() = result is StreakResult.Protected
}
