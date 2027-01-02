package com.titan.core.domain.model

import kotlinx.serialization.Serializable

/**
 * A workout template as it is being written, before anybody has pressed SAVE.
 *
 * @param templateId the template being changed, or `0` for one that does not exist yet.
 * @param icon not edited by the editor and carried anyway.
 */
@Serializable
data class TemplateDraft(
    val templateId: Long,
    val name: String = "",
    val category: TemplateCategory? = null,
    val icon: String? = null,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val exercises: List<TemplateDraftExercise> = emptyList(),
)

/**
 * One line of a draft plan.
 *
 * @param key identity across a reorder, stable for the life of the draft.
 * @param notes not edited by the editor and carried.
 */
@Serializable
data class TemplateDraftExercise(
    val key: Long,
    val exerciseId: Long,
    val sets: List<TemplateDraftSet> = emptyList(),
    val supersetGroup: Int? = null,
    val notes: String? = null,
)

/**
 * One planned set of a draft line, as it is being typed.
 *
 * @param key identity within its exercise.
 * @param weight what is in the box, in [TemplateDraft.unitSystem]'s unit.
 * @param reps what is in the other box, on the same terms.
 * @param duration the time box of a timed exercise, `M:SS` or `H:MM:SS`, on the same terms.
 * @param distance the distance box of an endurance exercise, in kilometres or miles, on the same terms.
 * @param storedWeight the weight [weight] was filled in from, in milligrams, or null when there was none.
 * @param storedDistance the distance [distance] was filled in from, in centimetres, or null when there was none.
 * @param shownWeight the text [weight] was filled in with for [storedWeight], or null when it is not known.
 * @param shownDistance the text [distance] was filled in with for [storedDistance], or null when it is not known.
 */
@Serializable
data class TemplateDraftSet(
    val key: Long,
    val setType: SetType = SetType.NORMAL,
    val weight: String = "",
    val reps: String = "",
    val duration: String = "",
    val distance: String = "",
    val storedWeight: Long? = null,
    val storedDistance: Long? = null,
    val shownWeight: String? = null,
    val shownDistance: String? = null,
)
