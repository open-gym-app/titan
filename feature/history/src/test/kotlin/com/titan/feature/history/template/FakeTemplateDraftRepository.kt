package com.titan.feature.history.template

import com.titan.core.domain.model.TemplateDraft
import com.titan.core.domain.model.TemplateDraftFormat
import com.titan.core.domain.repository.TemplateDraftRepository

/** The template draft slot, in memory. */
internal class FakeTemplateDraftRepository(initial: TemplateDraft? = null) : TemplateDraftRepository {

    private var document: String? = initial?.let(TemplateDraftFormat::encode)

    /** Number of times [clear] was called, including the ones that had nothing to clear. */
    var clearCount = 0
        private set

    /** Set to have every [save] fail, which the editor is required to survive in silence. */
    var savesFail = false

    override suspend fun save(draft: TemplateDraft) {
        if (savesFail) error("the draft store is not writable")
        document = TemplateDraftFormat.encode(draft)
    }

    override suspend fun load(): TemplateDraft? = document?.let(TemplateDraftFormat::decode)

    override suspend fun clear() {
        clearCount++
        document = null
    }

    /** The stored draft as a value, for assertions that are about what was written. */
    val saved: TemplateDraft? get() = document?.let(TemplateDraftFormat::decode)
}
