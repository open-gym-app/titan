package com.titan.core.data.repository

import androidx.room.withTransaction
import com.titan.core.data.db.TitanDatabase
import com.titan.core.domain.repository.TransactionRunner
import javax.inject.Inject

/** [TransactionRunner] over Room, which binds a transaction to the coroutine. */
class RoomTransactionRunner @Inject constructor(private val database: TitanDatabase) : TransactionRunner {

    override suspend fun <T> run(block: suspend () -> T): T = database.withTransaction { block() }
}
