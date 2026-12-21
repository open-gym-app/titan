package com.titan.core.domain.fake

import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.ActiveSessionFormat
import com.titan.core.domain.repository.InProgressSessionRepository
import kotlinx.coroutines.CompletableDeferred

/** The in-progress draft, in memory, stored as the document [ActiveSessionFormat] writes. */
class FakeInProgressSessionRepository(initial: ActiveSession? = null) : InProgressSessionRepository {

    private var document: String? = initial?.let(ActiveSessionFormat::encode)

    /** Every draft written, oldest first. */
    val saves = mutableListOf<ActiveSession>()

    /** The draft as it now stands. */
    val draft: ActiveSession? get() = document?.let(ActiveSessionFormat::decode)

    /** Number of times [clear] was called, including the ones that had nothing to clear. */
    var clearCount = 0
        private set

    /** Thrown by [save]. */
    var saveFailure: Throwable? = null

    /** Thrown by [load]. */
    var loadFailure: Throwable? = null

    /** Thrown by [clear]. */
    var clearFailure: Throwable? = null

    /** Held closed by [holdLoad] until [releaseLoad]. */
    private var loadGate: CompletableDeferred<Unit>? = null

    override suspend fun save(session: ActiveSession) {
        saveFailure?.let { throw it }
        saves += session
        document = ActiveSessionFormat.encode(session)
    }

    override suspend fun load(): ActiveSession? {
        loadFailure?.let { throw it }
        val issued = draft
        loadGate?.await()
        return issued
    }

    /** Makes the next [load] wait for [releaseLoad]. */
    fun holdLoad() {
        loadGate = CompletableDeferred()
    }

    /** Lets a [load] held by [holdLoad] finish. */
    fun releaseLoad() {
        loadGate?.complete(Unit)
    }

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
