package com.titan.core.data.repository

import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.withRollupPostponed
import com.titan.core.domain.repository.HistoryImportRepository
import javax.inject.Inject
import javax.inject.Singleton

/** [HistoryImportRepository] over Room. Room binds a transaction to the coroutine. */
@Singleton
class HistoryImportRepositoryImpl @Inject constructor(private val database: TitanDatabase) : HistoryImportRepository {

    /** [block] must not read the rollup, which is recomputed after it. */
    override suspend fun <T> atomically(block: suspend () -> T): T = database.withRollupPostponed(block)

    override suspend fun forgetRecordsOfSessionsFinishedFrom(finishedAt: Long): Int =
        database.personalRecordDao().deleteForSessionsFinishedFrom(finishedAt)
}
