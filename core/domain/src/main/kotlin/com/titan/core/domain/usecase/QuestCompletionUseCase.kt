package com.titan.core.domain.usecase

import com.titan.core.domain.model.QuestCompletion
import com.titan.core.domain.model.QuestProgress
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.repository.QuestRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.ZoneOffset

/** Completes every quest a finished session newly met, and pays each one's XP. Runs after PR detection. */
class QuestCompletionUseCase(
    private val questProgress: QuestProgressUseCase,
    private val questRepository: QuestRepository,
    private val awardXp: AwardXpUseCase,
) {

    /**
     * Completes whatever the session newly met, in catalogue order, and returns the completions that happened here.
     *
     * @param finishedAt when the qualifying session finished.
     * @param into where each completion lands as it happens, and what is returned.
     */
    suspend operator fun invoke(
        finishedAt: Instant,
        into: MutableList<QuestCompletion> = mutableListOf(),
    ): List<QuestCompletion> {
        val date = finishedAt.atZone(ZoneOffset.UTC).toLocalDate()
        val board = questProgress.at(date).first()

        board
            .filter { !it.isComplete && it.quest.isMetBy(it.progress) }
            .forEach { row -> complete(row, finishedAt)?.let { into += it } }
        return into
    }

    /** The completion, or null when the row was already there. */
    private suspend fun complete(
        row: QuestProgress,
        finishedAt: Instant,
    ): QuestCompletion? =
        withContext(NonCancellable) {
            val written = questRepository.completeQuest(
                questId = row.quest.id,
                periodStart = row.periodStart,
                completedAt = finishedAt,
            )
            if (!written) return@withContext null

            QuestCompletion(
                quest = row.quest,
                periodStart = row.periodStart,
                completedAt = finishedAt,
                xp = awardXp(XpEvent.QuestCompleted(row.quest.id, row.quest.xpReward)),
            )
        }
}
