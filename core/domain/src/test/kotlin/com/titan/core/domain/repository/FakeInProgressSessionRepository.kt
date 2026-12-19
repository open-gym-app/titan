package com.titan.core.domain.repository

import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.ActiveSessionFormat

/**
 * In-memory [InProgressSessionRepository] for domain tests, standing in for whatever `:core:data` ends up storing the
 * draft in.
 */
class FakeInProgressSessionRepository(initial: ActiveSession? = null) : InProgressSessionRepository {

    private var document: String? = initial?.let(ActiveSessionFormat::encode)

    /** Number of times [save] was called, to catch writes that should not have happened. */
    var saveCount = 0
        private set

    /** Number of times [clear] was called, including the ones that had nothing to clear. */
    var clearCount = 0
        private set

    /** Thrown by [clear]. */
    var clearFailure: Throwable? = null

    override suspend fun save(session: ActiveSession) {
        saveCount++
        document = ActiveSessionFormat.encode(session)
    }

    override suspend fun load(): ActiveSession? = document?.let(ActiveSessionFormat::decode)

    override suspend fun clear() {
        clearCount++
        clearFailure?.let { throw it }
        document = null
    }

    /** The raw stored document, for tests that assert on the format. */
    val stored: String? get() = document

    /** Replaces the stored document with [text] without going through [save]. */
    fun corrupt(text: String) {
        document = text
    }
}
