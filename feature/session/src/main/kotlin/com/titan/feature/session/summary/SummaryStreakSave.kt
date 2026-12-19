package com.titan.feature.session.summary

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.StreakProtection

/**
 * The one thing the recap says about the streak: that the short week this session revealed was paid for out of the
 * monthly allowance, and how much of it is left.
 *
 * @property streakWeeks the streak as it stands after this session.
 * @property protectionsRemaining what is left of the month's allowance after this spend.
 */
@Immutable
data class SummaryStreakSave(
    val streakWeeks: Int,
    val protectionsRemaining: Int,
) {

    /** How many the month holds. */
    val allowance: Int get() = StreakProtection.MONTHLY_ALLOWANCE

    companion object {

        /** [progression] as something to draw, or null when this session spent nothing. */
        fun from(progression: SessionProgression): SummaryStreakSave? {
            val streak = progression.streak ?: return null
            if (!streak.protectionConsumed) return null
            return SummaryStreakSave(
                streakWeeks = streak.weeks,
                protectionsRemaining = streak.protectionsRemaining,
            )
        }
    }
}
