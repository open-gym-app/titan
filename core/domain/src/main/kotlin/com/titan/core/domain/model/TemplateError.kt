package com.titan.core.domain.model

/** Every way a workout template write can be refused. */
sealed class TemplateError(message: String) : IllegalArgumentException(message) {

    /** The name was blank. */
    data object EmptyName : TemplateError(
        "a template must have a name",
    )

    /** A template with no exercises plans nothing. */
    data object NoExercises : TemplateError(
        "a template must have at least one exercise",
    )

    /** Another template already carries this name, compared case-insensitively. */
    data class DuplicateName(val name: String) :
        TemplateError(
            "a template named \"$name\" already exists",
        )

    /**
     * The superset grouping of the exercise list is not one that can be stored: a superset is split by an exercise that
     * is not in it.
     */
    data class InvalidSuperset(val reason: String) : TemplateError(reason)

    /** The template being updated, deleted or applied is not in the repository. */
    data class NotFound(val templateId: Long) :
        TemplateError(
            "template $templateId does not exist",
        )
}
