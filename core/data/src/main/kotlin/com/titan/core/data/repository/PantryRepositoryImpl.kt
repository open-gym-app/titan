package com.titan.core.data.repository

import android.database.sqlite.SQLiteConstraintException
import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.dao.FoodStock
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.domain.gamification.Collectibles
import com.titan.core.domain.model.PantryEntry
import com.titan.core.domain.model.PantrySource
import com.titan.core.domain.repository.PantryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class PantryRepositoryImpl @Inject constructor(private val database: TitanDatabase) : PantryRepository {

    private val dao get() = database.pantryDao()

    /** What is in stock. Distinct. */
    override fun observePantry(): Flow<List<PantryEntry>> =
        dao.observeStock(Collectibles.FOOD.map { it.id }).map { rows ->
            val stockByFood = rows.associateBy(FoodStock::collectibleId)
            Collectibles.FOOD.map { food ->
                val stock = stockByFood[food.id]
                PantryEntry(
                    food = food,
                    count = stock?.held ?: 0,
                    isNew = stock?.isNew ?: false,
                    newestFrom = stock?.sessionId?.let { PantrySource(it, stock.sessionName, stock.sessionFinishedAt) },
                )
            }
        }.distinctUntilChanged()

    override suspend fun oldestInStock(foodId: String): Long? = dao.oldestInStock(foodId)

    override suspend fun consume(
        collectedItemId: Long,
        petId: Long,
        fedAt: Long,
    ) {
        try {
            dao.insertFeed(PetFeedEntity(collectedItemId = collectedItemId, petId = petId, fedAt = fedAt))
        } catch (failure: SQLiteConstraintException) {
            throw IllegalStateException("drop row $collectedItemId was already eaten, or is not there", failure)
        }
    }

    override suspend fun markSeen(foodId: String) = dao.markSeen(foodId)

    override suspend fun <T> atomically(block: suspend () -> T): T = database.withTransaction { block() }
}
