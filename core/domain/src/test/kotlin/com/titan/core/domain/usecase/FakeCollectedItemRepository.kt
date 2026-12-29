package com.titan.core.domain.usecase

import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.CollectedItem
import com.titan.core.domain.model.CollectibleKind
import com.titan.core.domain.repository.CollectedItemRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.Instant

/** The collectible inventory, in memory. */
class FakeCollectedItemRepository(private val hatchedEggs: Flow<Set<Long>> = flowOf(emptySet())) :
    CollectedItemRepository {

    private val drops = MutableStateFlow<List<CollectedItem>>(emptyList())

    /** Every drop written, oldest first, for asserting what a pass actually banked. */
    val recorded: List<CollectedItem> get() = drops.value

    /** When set, the next [recordDrop] throws it. */
    var failNext: Throwable? = null

    /** Newest first and without food, as the query's `NOT IN` and `ORDER BY acquired_at DESC, id DESC` return them. */
    override fun observeRecent(limit: Int): Flow<List<CollectedItem>> {
        require(limit >= 1) { "a recent-drops read must ask for at least one, was $limit" }
        return drops.map { held ->
            held.filter { Collectibles.byId(it.collectibleId)?.kind != CollectibleKind.FOOD }
                .sortedWith(compareByDescending<CollectedItem> { it.acquiredAt }.thenByDescending { it.id })
                .take(limit)
        }
    }

    override suspend fun recordDrop(
        collectibleId: String,
        source: String,
        acquiredAt: Instant,
        sessionId: Long?,
    ) {
        failNext?.let {
            failNext = null
            throw it
        }
        drops.value += CollectedItem(
            id = drops.value.size + 1L,
            collectibleId = collectibleId,
            source = source,
            acquiredAt = acquiredAt,
        )
    }

    override suspend fun find(id: Long): CollectedItem? = drops.value.firstOrNull { it.id == id }

    override fun observeUnhatchedEggs(): Flow<List<CollectedItem>> =
        combine(drops, hatchedEggs) { held, gone ->
            held.filter { it.collectibleId == Collectibles.PET_EGG.id && it.id !in gone }
                .sortedWith(compareBy<CollectedItem> { it.acquiredAt }.thenBy { it.id })
        }
}
