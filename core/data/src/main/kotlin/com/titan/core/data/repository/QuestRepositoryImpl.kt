package com.titan.core.data.repository

import com.titan.core.data.db.dao.QuestCompletionDao
import com.titan.core.data.db.entity.QuestCompletionEntity
import com.titan.core.domain.repository.QuestRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** The quest completions, over Room. Periods are stored as epoch days. */
class QuestRepositoryImpl @Inject constructor(private val questCompletionDao: QuestCompletionDao) : QuestRepository {

    override fun observeCompletedIds(periodStart: LocalDate): Flow<Set<String>> =
        questCompletionDao.observeCompletedIds(periodStart.toEpochDay()).map { it.toSet() }

    override suspend fun completeQuest(
        questId: String,
        periodStart: LocalDate,
        completedAt: Instant,
    ): Boolean =
        questCompletionDao.insertIfAbsent(
            QuestCompletionEntity(
                questId = questId,
                periodStart = periodStart.toEpochDay(),
                completedAt = completedAt.toEpochMilli(),
            ),
        )
}
