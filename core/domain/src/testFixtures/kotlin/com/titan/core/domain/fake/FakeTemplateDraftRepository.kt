package com.titan.core.domain.fake

import com.titan.core.domain.model.TemplateDraft
import com.titan.core.domain.model.TemplateDraftFormat
import com.titan.core.domain.repository.TemplateDraftRepository

/** The half-built template draft, in memory, stored as the document [TemplateDraftFormat] writes. */
class FakeTemplateDraftRepository(initial: TemplateDraft? = null) : TemplateDraftRepository {

    private var document: String? = initial?.let(TemplateDraftFormat::encode)

    /** The draft as it now stands. */
    val draft: TemplateDraft? get() = document?.let(TemplateDraftFormat::decode)

    /** Thrown by [save]. */
    var saveFailure: Throwable? = null

    /** Number of times [clear] was called, including the ones that had nothing to clear. */
    var clearCount = 0
        private set

    override suspend fun save(draft: TemplateDraft) {
        saveFailure?.let { throw it }
        document = TemplateDraftFormat.encode(draft)
    }

    override suspend fun load(): TemplateDraft? = draft

    override suspend fun clear() {
        clearCount++
        document = null
    }

    /** The raw stored document, for tests that assert on the format. */
    val stored: String? get() = document

    /** Replaces the stored document with [text] without going through [save]. */
    fun corrupt(text: String) {
        document = text
    }
}
