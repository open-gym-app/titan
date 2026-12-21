package com.titan.core.data.repository

import com.titan.core.data.db.dao.PetUnlockDao
import com.titan.core.domain.model.DropEvent
import com.titan.core.domain.model.OwnedItem
import com.titan.core.domain.model.UnseenDrop
import com.titan.core.domain.repository.UnlockRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class UnlockRepositoryImpl @Inject constructor(private val dao: PetUnlockDao) : UnlockRepository {

    override fun observeUnlocked(): Flow<Set<String>> = dao.observeKeys().map { it.toSet() }

    override fun observeOwned(): Flow<List<OwnedItem>> =
        dao.observeAll().map { rows -> rows.map { OwnedItem(it.key, it.unlockedAt, it.origin, it.seenAt) } }

    override suspend fun markItemSeen(
        key: String,
        at: Long,
    ) = dao.markItemSeen(key, at)

    override suspend fun claimDrop(
        event: DropEvent,
        at: Long,
        roll: (owned: Set<String>) -> String?,
    ): UnlockRepository.ClaimResult =
        dao.claim(event.key, at, roll)
            ?.let { UnlockRepository.ClaimResult.Rolled(it.itemKey) }
            ?: UnlockRepository.ClaimResult.AlreadyClaimed

    override suspend fun claimedEvents(): Set<String> = dao.claimedEvents().toSet()

    override fun observeUnseenDrops(): Flow<List<UnseenDrop>> =
        dao.observeUnseen().map { rows ->
            rows.mapNotNull { row -> row.itemKey?.let { UnseenDrop(row.event, it, row.rolledAt) } }
        }

    override suspend fun markSeen(eventKeys: List<String>) = dao.markSeen(eventKeys)
}
