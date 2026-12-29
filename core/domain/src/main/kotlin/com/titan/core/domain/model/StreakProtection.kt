package com.titan.core.domain.model

import java.time.Instant
import java.time.YearMonth

/**
 * The allowance that saves a streak the user would otherwise have broken, and what is left of it this month.
 *
 * @property remaining how many are left in [period], never negative and never above [MONTHLY_ALLOWANCE] for a state
 *   that has been through [replenishedFor].
 * @property period the month [remaining] belongs to, or null for a user whose allowance has never been touched.
 * @property lastConsumedAt when a protection was last spent, or null if none ever has been.
 */
data class StreakProtection(
    val remaining: Int = MONTHLY_ALLOWANCE,
    val period: YearMonth? = null,
    val lastConsumedAt: Instant? = null,
) {

    init {
        require(remaining >= 0) { "remaining cannot be negative, was $remaining" }
    }

    /** Whether there is anything left to spend this month. */
    val hasProtection: Boolean get() = remaining > 0

    /** This allowance as it stands in [month]. */
    fun replenishedFor(month: YearMonth): StreakProtection =
        when {
            period != month -> copy(remaining = MONTHLY_ALLOWANCE, period = month)
            remaining > MONTHLY_ALLOWANCE -> copy(remaining = MONTHLY_ALLOWANCE)
            else -> this
        }

    /**
     * This allowance with one protection spent at [at].
     *
     * @throws IllegalStateException if nothing is left.
     */
    fun consumedAt(at: Instant): StreakProtection {
        check(hasProtection) { "no protection left to consume in $period" }
        return copy(remaining = remaining - 1, lastConsumedAt = at)
    }

    companion object {

        /** How many protections a month holds. */
        const val MONTHLY_ALLOWANCE = 1
    }
}
