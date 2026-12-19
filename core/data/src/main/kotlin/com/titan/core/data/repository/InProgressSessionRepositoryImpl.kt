package com.titan.core.data.repository

import android.content.Context
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.file.AtomicDocument
import com.titan.core.domain.model.ActiveSession
import com.titan.core.domain.model.ActiveSessionFormat
import com.titan.core.domain.repository.InProgressSessionRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject
import javax.inject.Singleton

/** The in-progress workout draft, as one JSON file encoded by [ActiveSessionFormat]. Any read failure is null. */
@Singleton
class InProgressSessionRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : InProgressSessionRepository {

    private val document = AtomicDocument(context.filesDir, DOCUMENT_NAME, ioDispatcher)

    override suspend fun save(session: ActiveSession) {
        document.write { ActiveSessionFormat.encode(session) }
    }

    override suspend fun load(): ActiveSession? = document.read()?.let(ActiveSessionFormat::decode)

    override suspend fun clear() = document.delete()

    /** The file names, read by `:app`'s `BackupRulesTest`. */
    companion object {
        const val DOCUMENT_NAME = "in-progress-session.json"

        const val SCRATCH_NAME = DOCUMENT_NAME + AtomicDocument.SCRATCH_SUFFIX
    }
}
