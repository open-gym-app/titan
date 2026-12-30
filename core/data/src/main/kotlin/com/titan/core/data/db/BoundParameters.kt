package com.titan.core.data.db

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOf

/** Fewer than the 999 parameters SQLite 3.18 binds in one statement. */
private const val MAX_IDS_PER_READ = 900

/** The rows [read] observes for these ids, read in as many statements as their number takes. */
fun <T> Collection<Long>.observeInChunks(read: (ids: List<Long>) -> Flow<List<T>>): Flow<List<T>> =
    when {
        isEmpty() -> flowOf(emptyList())
        size <= MAX_IDS_PER_READ -> read(toList())
        else -> combine(chunked(MAX_IDS_PER_READ).map(read)) { parts -> parts.asList().flatten() }
    }
