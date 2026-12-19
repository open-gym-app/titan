package com.titan.core.domain.backup

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Serialises the operations that take the whole of the user's data at once: an export, manual or automatic, a restore,
 * "delete all data", and an import from another app. Taken before `SessionLifecycleLock` by whatever holds both.
 */
class BackupLock {

    private val mutex = Mutex()

    /** Runs [block] with no other export, restore, delete-all or import running, waiting for one that is. */
    suspend fun <T> exclusively(block: suspend () -> T): T = mutex.withLock { block() }

    companion object {

        /** The instance the use cases default to and the graph binds. */
        val SHARED = BackupLock()
    }
}
