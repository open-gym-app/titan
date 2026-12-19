package com.titan.core.domain.repository

import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

/** What has been completed, per quest and per period. */
interface QuestRepository {

    /** The quest ids completed in the period opening on [periodStart]. */
    fun observeCompletedIds(periodStart: LocalDate): Flow<Set<String>>

    /**
     * Records [questId] as completed for the period opening on [periodStart], and answers whether this call is the one
     * that wrote it. The atomic half of "pay once".
     *
     * @param completedAt when the qualifying session finished, not when the row was written.
     * @return `true` when the completion was written here, `false` when it was already on file.
     */
    suspend fun completeQuest(
        questId: String,
        periodStart: LocalDate,
        completedAt: Instant,
    ): Boolean
}
