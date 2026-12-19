package com.titan.core.data.repository

import com.titan.core.domain.model.SessionState
import com.titan.core.domain.repository.SessionStateRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/** The running session's lifecycle state, in memory only. Must be `@Singleton`. */
@Singleton
class SessionStateRepositoryImpl @Inject constructor() : SessionStateRepository {

    private val mutableState = MutableStateFlow<SessionState>(SessionState.Idle)

    override fun observe(): Flow<SessionState> = mutableState.asStateFlow()

    override suspend fun update(state: SessionState) {
        mutableState.value = state
    }
}
