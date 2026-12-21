package com.titan.core.data.repository

import com.titan.core.data.db.dao.CollectedItemDao
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.repository.CollectedItemRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

class CollectedItemRepositoryImpl @Inject constructor(private val collectedItemDao: CollectedItemDao) :
    CollectedItemRepository {

    /** SQLite reads a negative `LIMIT` as no limit. */
    override fun observeRecent(limit: Int): Flow<List<CollectedItem>> {
        require(limit >= 1) { "a recent-drops read must ask for at least one, was $limit" }
        return collectedItemDao.observeRecent(limit, excluding = FOOD_IDS)
            .map { rows -> rows.map(CollectedItemEntity::toDomain) }
    }

    override suspend fun find(id: Long): CollectedItem? = collectedItemDao.find(id)?.toDomain()

    override fun observeUnhatchedEggs(): Flow<List<CollectedItem>> =
        collectedItemDao.observeUnhatched(Collectibles.PET_EGG.id)
            .map { rows -> rows.map(CollectedItemEntity::toDomain) }

    override suspend fun recordDrop(
        collectibleId: String,
        source: String,
        acquiredAt: Instant,
        sessionId: Long?,
    ) {
        collectedItemDao.insert(
            CollectedItemEntity(
                collectibleId = collectibleId,
                source = source,
                acquiredAt = acquiredAt.toEpochMilli(),
                sessionId = sessionId,
            ),
        )
    }

    private companion object {
        /** The ids [observeRecent] leaves out. */
        val FOOD_IDS: List<String> = Collectibles.FOOD.map { it.id }
    }
}

private fun CollectedItemEntity.toDomain(): CollectedItem =
    CollectedItem(
        id = id,
        collectibleId = collectibleId,
        source = source,
        acquiredAt = Instant.ofEpochMilli(acquiredAt),
    )
