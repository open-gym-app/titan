package com.titan.core.domain.usecase

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Serializes the writes that read a session's shape before changing it. Not reentrant. */
class SessionLifecycleLock {

    private val mutex = Mutex()

    suspend fun <T> withTransition(block: suspend () -> T): T = mutex.withLock { block() }

    companion object {
        /** The lock the use cases default to. */
        val SHARED = SessionLifecycleLock()
    }
}
