package com.titan.core.data.repository

import android.content.Context
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.file.AtomicDocument
import com.titan.core.domain.model.TemplateDraft
import com.titan.core.domain.model.TemplateDraftFormat
import com.titan.core.domain.repository.TemplateDraftRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The half-built template, as one JSON file encoded by [TemplateDraftFormat].
 *
 * @see AtomicDocument for the write that survives being killed partway through.
 */
@Singleton
class TemplateDraftRepositoryImpl @Inject constructor(
    @ApplicationContext context: Context,
    @IoDispatcher ioDispatcher: CoroutineDispatcher,
) : TemplateDraftRepository {

    private val document = AtomicDocument(context.filesDir, DOCUMENT_NAME, ioDispatcher)

    override suspend fun save(draft: TemplateDraft) {
        document.write { TemplateDraftFormat.encode(draft) }
    }

    override suspend fun load(): TemplateDraft? = document.read()?.let(TemplateDraftFormat::decode)

    override suspend fun clear() = document.delete()

    /** The file names, read by `:app`'s `BackupRulesTest`. */
    companion object {
        const val DOCUMENT_NAME = "template-draft.json"

        const val SCRATCH_NAME = DOCUMENT_NAME + AtomicDocument.SCRATCH_SUFFIX
    }
}
