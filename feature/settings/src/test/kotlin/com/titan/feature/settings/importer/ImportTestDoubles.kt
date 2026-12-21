package com.titan.feature.settings.importer

import com.titan.core.domain.fake.aSession
import com.titan.core.domain.fake.unused
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.HistoryImportRequest
import com.titan.core.domain.importer.HistoryImportRun
import com.titan.core.domain.importer.HistoryImportRunner
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.repository.SessionRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The worker running an import, as the screen sees it: a state the test sets, and a record of what the screen asked
 * for.
 */
class FakeHistoryImportRunner(initial: HistoryImportRun = HistoryImportRun.None) : HistoryImportRunner {

    val run = MutableStateFlow(initial)
    val started = mutableListOf<HistoryImportRequest>()
    var cancels = 0
        private set
    var dismissals = 0
        private set

    /** When set, starting throws it. */
    var startFailure: Throwable? = null

    override fun observe(): Flow<HistoryImportRun> = run

    override suspend fun start(request: HistoryImportRequest) {
        startFailure?.let { throw it }
        started += request
        run.value = HistoryImportRun.Running(request, HistoryImportProgress.Reading)
    }

    override suspend fun cancel() {
        cancels++
    }

    override suspend fun dismiss() {
        dismissals++
        run.value = HistoryImportRun.None
    }
}

/** The one read the import screen makes of the sessions: whether a workout is in progress. */
class FakeActiveSessions(active: WorkoutSession? = null) : SessionRepository by unused() {

    val active = MutableStateFlow(active)

    override fun getActive(): Flow<WorkoutSession?> = active
}

/** A workout that is still open. */
val OPEN_WORKOUT = aSession(id = 7, createdAt = 1L)
