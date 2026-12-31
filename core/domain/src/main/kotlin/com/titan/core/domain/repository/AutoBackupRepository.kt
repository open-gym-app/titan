package com.titan.core.domain.repository

import com.titan.core.domain.backup.AutoBackupSchedule
import kotlinx.coroutines.flow.Flow
import java.io.IOException

/** The weekly auto-backup's own durable state: the toggle, and how the last run went. */
interface AutoBackupRepository {

    /** The schedule as it stands, re-emitted on every change. Never fails. */
    fun observe(): Flow<AutoBackupSchedule>

    /**
     * The schedule as it stands, read once. A screen must not call this.
     *
     * @throws IOException if the store cannot be read.
     */
    suspend fun read(): AutoBackupSchedule

    /**
     * Records whether the user wants weekly backups.
     *
     * @throws IOException if the store cannot be written.
     */
    suspend fun setEnabled(enabled: Boolean)

    /**
     * Records that a run wrote a backup at [at], and clears any earlier failure.
     *
     * @param isRestorable whether that backup is small enough for a restore to read.
     * @throws IOException if the store cannot be written.
     */
    suspend fun recordSuccess(
        at: Long,
        isRestorable: Boolean,
    )

    /**
     * Records that a run gave up at [at], leaving the last success where it is.
     *
     * @throws IOException if the store cannot be written.
     */
    suspend fun recordFailure(at: Long)

    /**
     * Forgets when a run last wrote a backup and when one last gave up, leaving the toggle as it is.
     *
     * @throws IOException if the store cannot be written.
     */
    suspend fun forgetRuns()
}
