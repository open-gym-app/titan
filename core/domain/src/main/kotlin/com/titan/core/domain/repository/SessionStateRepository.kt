package com.titan.core.domain.repository

import com.titan.core.domain.model.SessionState
import kotlinx.coroutines.flow.Flow

/**
 * Holds the lifecycle state of the session currently in progress, separately from [SessionRepository], which owns the
 * persisted rows. Implementations are conflated: [observe] emits the current state to every new collector at once.
 */
interface SessionStateRepository {

    /** The current state, re-emitted on every change. */
    fun observe(): Flow<SessionState>

    /** Replaces the current state. */
    suspend fun update(state: SessionState)
}
