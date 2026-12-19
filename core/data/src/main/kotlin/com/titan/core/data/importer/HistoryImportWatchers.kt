package com.titan.core.data.importer

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import java.util.concurrent.atomic.AtomicInteger
import javax.inject.Inject
import javax.inject.Singleton

/** Counts the collectors of [WorkManagerHistoryImportRunner.observe]. */
@Singleton
class HistoryImportWatchers @Inject constructor() {

    private val count = AtomicInteger(0)

    val anyone: Boolean get() = count.get() > 0

    /** [flow], counted as a watcher for as long as each of its collections lasts. */
    fun <T> counting(flow: Flow<T>): Flow<T> =
        flow
            .onStart { count.incrementAndGet() }
            .onCompletion { count.decrementAndGet() }
}
