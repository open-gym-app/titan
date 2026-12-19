package com.titan.core.domain.model

/** What one finished session did to the user's streak. */
sealed interface StreakResult {

    /** The streak to store once this result is applied, given the [currentStreak] it was computed against. */
    fun streakAfter(currentStreak: Int): Int

    /** The session met the week's goal. */
    data class Incremented(val newStreak: Int) : StreakResult {
        override fun streakAfter(currentStreak: Int): Int = newStreak
    }

    /**
     * The session counted towards its week without moving the streak: the goal is not met yet, or was already met
     * earlier in the week.
     */
    data object Counted : StreakResult {
        override fun streakAfter(currentStreak: Int): Int = currentStreak
    }

    /** The week before this session's fell short of the goal, or whole weeks went by without training. */
    data class Reset(val newStreak: Int) : StreakResult {
        override fun streakAfter(currentStreak: Int): Int = newStreak
    }

    /**
     * The streak would have broken, and a protection was spent to keep it.
     *
     * @property protectionsRemaining what is left of the month's allowance after this one was spent.
     */
    data class Protected(
        val newStreak: Int,
        val protectionsRemaining: Int,
    ) : StreakResult {
        override fun streakAfter(currentStreak: Int): Int = newStreak
    }

    /** The session did not count at all: it finished at or before the session the streak was last counted from. */
    data object Unchanged : StreakResult {
        override fun streakAfter(currentStreak: Int): Int = currentStreak
    }
}
