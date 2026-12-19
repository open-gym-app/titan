package com.titan.core.data.db.dao

import androidx.room.Dao
import androidx.room.RawQuery
import androidx.sqlite.db.SupportSQLiteQuery

/**
 * Every whole-table read, insert and delete an export or an import needs, composed from one facet per group of tables.
 */
@Dao
interface BackupDao :
    CatalogueBackupDao,
    TemplateBackupDao,
    HistoryBackupDao,
    ProgressionBackupDao,
    GamificationBackupDao,
    TitanBackupDao {

    /** Runs a `COUNT(*)`. A suspend DAO method. */
    @RawQuery
    suspend fun count(query: SupportSQLiteQuery): Long
}
