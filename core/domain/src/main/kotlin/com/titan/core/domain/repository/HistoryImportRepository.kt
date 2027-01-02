package com.titan.core.domain.repository

/** The two things an import from another app needs of the store that no other repository offers. */
interface HistoryImportRepository {

    /**
     * Runs [block] as one transaction over the whole store: every write any repository makes from inside it lands, or
     * none does. [block] must not read [ProgressionRepository]'s weekly, muscle or per-exercise totals, which are brought
     * up to date after it.
     */
    suspend fun <T> atomically(block: suspend () -> T): T

    /** Deletes every personal record set by a session that finished at or after [finishedAt], returning how many went. */
    suspend fun forgetRecordsOfSessionsFinishedFrom(finishedAt: Long): Int
}
