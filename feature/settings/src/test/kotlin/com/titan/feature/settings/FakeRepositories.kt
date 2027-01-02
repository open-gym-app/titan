package com.titan.feature.settings

import com.titan.core.domain.model.DataFootprint
import com.titan.core.domain.model.DefaultTemplate
import com.titan.core.domain.model.DefaultTemplateName
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.repository.DefaultTemplateCatalogue
import com.titan.core.domain.repository.LocalDataRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

class FakeLocalDataRepository(initial: DataFootprint = DataFootprint()) : LocalDataRepository {

    private val footprint = MutableStateFlow(initial)

    var deleteCount: Int = 0
        private set

    /** When set, [deleteAll] throws it. */
    var deleteFailure: Throwable? = null

    override fun observeFootprint(): Flow<DataFootprint> = footprint

    override suspend fun finishInterruptedDelete() = Unit

    override suspend fun deleteAll() {
        deleteCount++
        deleteFailure?.let { throw it }
        footprint.value = DataFootprint()
    }
}

/** The defaults, as plain names over one exercise each. */
class FakeDefaultTemplateCatalogue(vararg names: String) : DefaultTemplateCatalogue {

    private val defaults = names.map { name ->
        DefaultTemplate(
            name = DefaultTemplateName(name),
            category = TemplateCategory.GENERAL,
            exercises = listOf(TemplateExerciseDraft(exerciseId = 1L)),
        )
    }

    /** When set, both reads throw it. */
    var readFailure: Throwable? = null

    override suspend fun getNames(): List<DefaultTemplateName> {
        readFailure?.let { throw it }
        return defaults.map { it.name }
    }

    override suspend fun getAll(): List<DefaultTemplate> {
        readFailure?.let { throw it }
        return defaults
    }
}
