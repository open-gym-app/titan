package com.titan.core.domain.model

import java.time.Instant
import java.time.LocalDate

/**
 * A quest that was just completed, and the XP completing it paid.
 *
 * @property quest which quest, catalogue entry and all.
 * @property periodStart the first day of the period it was completed into.
 * @property completedAt when it was earned.
 * @property xp what the completion was worth and where it left the user.
 */
data class QuestCompletion(
    val quest: Quest,
    val periodStart: LocalDate,
    val completedAt: Instant,
    val xp: XpAward,
)
