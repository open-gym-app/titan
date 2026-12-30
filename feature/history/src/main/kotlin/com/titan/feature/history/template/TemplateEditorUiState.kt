package com.titan.feature.history.template

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.SetType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateSummary
import com.titan.core.domain.model.UnitSystem
import com.titan.core.domain.model.WorkoutTemplate
import kotlinx.serialization.Serializable
import kotlin.time.Duration

/**
 * Everything the template editor draws, as one value.
 *
 * @param name what the template is called, as edited.
 * @param category what it trains, as edited.
 * @param exercises the plan, in the order it will be performed.
 * @param estimatedDuration the pacing figure for the plan as edited, recomputed as exercises are added, dropped and
 *   repriced.
 * @param unitSystem the unit every weight on the page is typed and parsed in, read once with the template.
 * @param naming the name-and-category dialog's contents, or null when it is closed.
 * @param isNew this is a template being built.
 * @param isLoading the read has not come back yet.
 * @param isMissing the read came back with no such template.
 * @param isSaving the write is in flight.
 * @param isDirty the draft differs from what is stored.
 * @param isPickingExercises the exercise picker is open over this screen.
 * @param confirmingDiscard the user is being asked whether to throw the edits away.
 * @param isSaved the write landed and the screen is done.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class TemplateEditorUiState(
    val name: String = "",
    val category: TemplateCategory? = null,
    val exercises: List<TemplateExerciseRow> = emptyList(),
    val estimatedDuration: Duration = Duration.ZERO,
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val naming: TemplateNamingDraft? = null,
    val isNew: Boolean = false,
    val isLoading: Boolean = true,
    val isMissing: Boolean = false,
    val isSaving: Boolean = false,
    val isDirty: Boolean = false,
    val isPickingExercises: Boolean = false,
    val confirmingDiscard: Boolean = false,
    val isSaved: Boolean = false,
    val message: TemplateEditorMessage? = null,
) {

    /** The header row. */
    val summary: TemplateSummary
        get() = TemplateSummary(
            template = WorkoutTemplate(name = name, category = category),
            exerciseCount = exercises.size,
            estimatedDuration = estimatedDuration,
        )

    /** Whether anything in the plan was typed wrong. */
    val hasErrors: Boolean get() = exercises.any(TemplateExerciseRow::hasErrors)

    /** Whether SAVE does anything. */
    val canSave: Boolean
        get() = isDirty && !isSaving && !isSaved && !isMissing && !hasErrors &&
            name.isNotBlank() && exercises.isNotEmpty()

    /** Whether the page takes input at all. */
    val isEditable: Boolean get() = !isLoading && !isMissing && !isSaving

    /** There is a form on the page. */
    val isEditorDrawn: Boolean get() = !isLoading && !isMissing
}

/**
 * One exercise of the plan, and the sets it lays out.
 *
 * @param key identity across a reorder, stable for the life of the draft.
 * @param exercise the catalogue row, or null for an exercise deleted from the library.
 * @param sets what to perform, in order.
 * @param supersetLabel the `A1`/`A2` marker, or null for an exercise that stands alone.
 * @param supersetGroupName the group's own name — the `A` of `A1` — or null for an exercise that stands alone.
 * @param isLinkedToNext whether this exercise and the one after it are one superset.
 */
@Immutable
data class TemplateExerciseRow(
    val key: Long,
    val exerciseId: Long,
    val exercise: Exercise? = null,
    val sets: List<TemplateSetRow> = emptyList(),
    val supersetGroup: Int? = null,
    val supersetLabel: String? = null,
    val supersetGroupName: String? = null,
    val isLinkedToNext: Boolean = false,
) {

    /** How a set of this exercise is planned. */
    val exerciseType: ExerciseType get() = exercise?.type ?: ExerciseType.STRENGTH

    /** Whether anything on this line was typed wrong, wherever on it. */
    val hasErrors: Boolean get() = sets.any { it.errors.isNotEmpty() }

    /** Whether another set can be added. */
    val canAddSet: Boolean get() = sets.size < MAX_SETS_PER_EXERCISE
}

/**
 * One set of the plan, as the row it is typed into.
 *
 * @param key identity within its exercise, stable for the life of the draft.
 * @param setType the warm-up, the working set, the drop set.
 * @param weight in the ambient unit system's unit, like every weight field in the app.
 * @param reps how many.
 * @param duration the time, `M:SS` or `H:MM:SS`.
 * @param distance the distance, in the draft's `distanceEntryUnit`.
 * @param errors which of the figures holds something that cannot be stored.
 */
@Immutable
data class TemplateSetRow(
    val key: Long,
    val setType: SetType = SetType.NORMAL,
    val weight: String = "",
    val reps: String = "",
    val duration: String = "",
    val distance: String = "",
    val errors: Set<TemplateSetField> = emptySet(),
)

/** The figures a planned set carries, as the thing an error is about. */
enum class TemplateSetField {
    WEIGHT,
    REPS,
    DURATION,
    DISTANCE,
}

/** How many sets one exercise of a template may plan. */
const val MAX_SETS_PER_EXERCISE = 99

/** The name-and-category dialog's contents while it is up. */
@Immutable
@Serializable
data class TemplateNamingDraft(
    val name: String,
    val category: TemplateCategory? = null,
    val nameTaken: Boolean = false,
)

/** Something that happened and needs saying once. */
enum class TemplateEditorMessage {

    /** Some of the exercises picked are no longer in the catalogue and were left out. */
    EXERCISES_UNAVAILABLE,

    /** The exercise picked for a swap is no longer in the catalogue. */
    EXERCISE_UNAVAILABLE,

    /** The exercises picked were not added. */
    EDITOR_RESTARTED,

    /** The template could not be written. */
    SAVE_FAILED,
}
