package com.titan.core.data.repository

import android.content.Context
import android.content.res.Configuration
import com.titan.core.data.db.DefaultTemplates
import com.titan.core.data.db.dao.ExerciseDao
import com.titan.core.data.di.IoDispatcher
import com.titan.core.domain.model.DefaultTemplate
import com.titan.core.domain.model.DefaultTemplateName
import com.titan.core.domain.repository.DefaultTemplateCatalogue
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * [DefaultTemplates], named in the phone's current language and resolved against this database's catalogue. Names and
 * ids are read on every call.
 *
 * @param ioDispatcher what the resource reads run on.
 */
@Singleton
class DefaultTemplateCatalogueImpl @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val exerciseDao: ExerciseDao,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : DefaultTemplateCatalogue {

    private val shippedNames: List<Set<String>> by lazy {
        val localised = SHIPPED_LANGUAGES.map { tag ->
            context.createConfigurationContext(
                Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) },
            )
        }
        DefaultTemplates.all.map { spec -> localised.mapTo(mutableSetOf()) { it.getString(spec.nameRes) } }
    }

    override suspend fun getNames(): List<DefaultTemplateName> =
        withContext(ioDispatcher) {
            DefaultTemplates.all.zip(shippedNames) { spec, names ->
                val current = context.getString(spec.nameRes)
                DefaultTemplateName(current = current, everyLanguage = names + current)
            }
        }

    override suspend fun getAll(): List<DefaultTemplate> {
        val resolve = DefaultTemplates.resolverOver(exerciseDao.getSeededByName(DefaultTemplates.exerciseNames))

        return DefaultTemplates.all.zip(getNames()).mapNotNull { (spec, name) ->
            val drafts = spec.toDrafts(resolve) ?: return@mapNotNull null
            DefaultTemplate(name = name, category = spec.category, exercises = drafts)
        }
    }

    internal companion object {

        /** The languages `:core:data` translates the defaults into. */
        val SHIPPED_LANGUAGES = listOf("en", "fr", "es", "pt-BR")
    }
}
