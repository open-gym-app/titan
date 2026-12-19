package com.titan.core.domain.repository

import com.titan.core.domain.model.TemplateDraft
import com.titan.core.domain.model.TemplateDraftFormat

/**
 * In-memory [TemplateDraftRepository] for domain tests, standing in for whatever `:core:data` ends up storing the draft
 * in.
 */
class FakeTemplateDraftRepository(initial: TemplateDraft? = null) : TemplateDraftRepository {

    private var document: String? = initial?.let(TemplateDraftFormat::encode)

    /** Number of times [save] was called, to catch writes that should not have happened. */
    var saveCount = 0
        private set

    /** Number of times [clear] was called, including the ones that had nothing to clear. */
    var clearCount = 0
        private set

    override suspend fun save(draft: TemplateDraft) {
        saveCount++
        document = TemplateDraftFormat.encode(draft)
    }

    override suspend fun load(): TemplateDraft? = document?.let(TemplateDraftFormat::decode)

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
