package com.titan.core.data.notification

import android.content.Context
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.file.AtomicDocument
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

/** When the soonest armed reminder is due, in epoch milliseconds, kept in a file under `no_backup/` until it is shown. */
@Singleton
class ArmedReminder @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) {

    private val document = AtomicDocument(context.noBackupFilesDir, DOCUMENT_NAME, ioDispatcher)

    private val lock = Mutex()

    /** Runs [block] with no other [exclusively] or [claim] in between. Not reentrant. */
    suspend fun <T> exclusively(block: suspend () -> T): T = lock.withLock { block() }

    /**
     * Takes the reminder firing at [nowMillis], and forgets the stored time.
     *
     * @return false when the stored time is still to come: a sync has already dealt with the one firing.
     */
    suspend fun claim(nowMillis: Long): Boolean =
        exclusively {
            val isUnclaimed = get().let { it == null || it <= nowMillis }
            if (isUnclaimed) set(null)
            isUnclaimed
        }

    /** Replaces the stored time with [at], or forgets it for null. */
    suspend fun set(at: Long?) = if (at == null) document.delete() else document.write { at.toString() }

    /** The stored time, or null when no reminder is armed or the file can't be read. */
    suspend fun get(): Long? = document.read()?.toLongOrNull()

    companion object {
        const val DOCUMENT_NAME = "armed-reminder"
    }
}
