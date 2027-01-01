package com.titan.core.domain.fake

import com.titan.core.domain.model.SessionRef
import com.titan.core.domain.repository.PendingRewardsRepository

/** The session whose rewards are unpaid, in memory. */
class FakePendingRewardsRepository(var pending: SessionRef? = null) : PendingRewardsRepository {

    /** Every session saved, oldest first. */
    val saves = mutableListOf<SessionRef>()

    /** Thrown by [save]. */
    var saveFailure: Throwable? = null

    /** Thrown by [clear]. */
    var clearFailure: Throwable? = null

    /** Run by [save] and by [clear], before either changes anything. */
    var beforeChange: () -> Unit = {}

    override suspend fun save(session: SessionRef) {
        beforeChange()
        saveFailure?.let { throw it }
        saves += session
        pending = session
    }

    override suspend fun load(): SessionRef? = pending

    override suspend fun clear() {
        beforeChange()
        clearFailure?.let { throw it }
        pending = null
    }
}
