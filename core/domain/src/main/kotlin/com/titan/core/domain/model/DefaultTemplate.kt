package com.titan.core.domain.model

/**
 * One of the templates the app ships with, as it would be written today: named in the device's current language, its
 * exercises resolved to the ids this database gave the seeded catalogue.
 *
 * @property exercises in order, ready for [com.titan.core.domain.usecase.CreateTemplateUseCase].
 */
data class DefaultTemplate(
    val name: DefaultTemplateName,
    val category: TemplateCategory,
    val exercises: List<TemplateExerciseDraft>,
)

/**
 * What a default is called, in the language it would be written in now and in every language the app ships.
 *
 * @property current in the device's current language: what a restored default is called and what the restore dialog
 *   lists.
 * @property everyLanguage the name in each language the app ships, [current] among them even when the device's language
 *   is not one of those (a pseudolocale, say).
 */
data class DefaultTemplateName(
    val current: String,
    val everyLanguage: Set<String>,
) {

    /** A name the app ships in only one language, or a test's. */
    constructor(name: String) : this(name, setOf(name))
}
