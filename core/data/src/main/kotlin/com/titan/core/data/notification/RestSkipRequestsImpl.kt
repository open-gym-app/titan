package com.titan.core.data.notification

import com.titan.core.domain.timer.RestSkipRequests
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * "Skip rest" presses, from the notification to a live screen. No replay. [skip] suspends until every subscriber has
 * taken the value.
 */
@Singleton
class RestSkipRequestsImpl @Inject constructor() : RestSkipRequests {

    private val requests = MutableSharedFlow<Long>()

    override val skipped: Flow<Long> = requests.asSharedFlow()

    override suspend fun skip(sessionId: Long) {
        requests.emit(sessionId)
    }
}
