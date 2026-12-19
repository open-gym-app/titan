package com.titan.feature.session.summary

import androidx.compose.runtime.Immutable
import com.titan.core.domain.model.MuscleGroup
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.SessionStats
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.ui.component.MuscleContribution
import com.titan.feature.session.summary.component.CaloriesLabel

/**
 * Everything the session recap draws, as one value.
 *
 * @param mode which of the two the screen is.
 * @param header the session's name and window, or null while [isLoading] and for a session id that no longer resolves.
 * @param stats the figures, straight from `SessionStatsCalculator`.
 * @param records the personal records set during this session, with the exercise each belongs to.
 * @param muscles the muscle breakdown, longest bar first.
 * @param primaryMuscles the groups worked as a prime mover, for the diagram.
 * @param secondaryMuscles the groups that assisted.
 * @param exercises the per-exercise breakdown, in the order they were performed.
 * @param celebration what finishing earned — XP, the level it moved, the milestones it unlocked — or null when there is
 *   nothing to celebrate.
 * @param streakSave whether the short week this session revealed was paid for out of the streak-protection allowance,
 *   or null.
 * @param notes the session's stored note, or null for one that has none.
 * @param notesDraft what is in the note field, or null when the note is not being edited.
 * @param isSavingNotes a note write is in flight.
 * @param templateName what is in the "save as template" dialog's name field, or null when the dialog is closed.
 * @param templateCategory what the dialog's category chips have selected, or null for a template saved without one.
 * @param isSavingTemplate the template write is in flight.
 * @param templateNameTaken the last attempt was refused.
 * @param nameDraft what is in the rename field, or null when the dialog is closed.
 * @param isSavingName a rename write is in flight.
 * @param isConfirmingDelete the delete confirmation is up.
 * @param isDeleting the delete is in flight.
 * @param isDeleted the session has been deleted.
 * @param isLoading the reads have not come back yet.
 * @param message a one-shot outcome to show and forget.
 */
@Immutable
data class SessionSummaryUiState(
    val mode: SessionSummaryMode = SessionSummaryMode.JUST_FINISHED,
    val header: SummaryHeader? = null,
    val stats: SessionStats? = null,
    val records: List<SummaryRecord> = emptyList(),
    val muscles: List<MuscleContribution> = emptyList(),
    val primaryMuscles: List<MuscleGroup> = emptyList(),
    val secondaryMuscles: List<MuscleGroup> = emptyList(),
    val exercises: List<SummaryExerciseRow> = emptyList(),
    val celebration: SummaryCelebration? = null,
    val streakSave: SummaryStreakSave? = null,
    val notes: String? = null,
    val notesDraft: String? = null,
    val isSavingNotes: Boolean = false,
    val rating: Int? = null,
    val calories: Int? = null,
    /** What the card says beside [calories]: that it is Titan's estimate, or that it was read from Health Connect. */
    val caloriesLabel: CaloriesLabel? = null,
    /** The calories being typed, or null when that row is not being edited. */
    val caloriesDraft: String? = null,
    /**
     * The average heart rate over the workout, in beats per minute, as read from Health Connect. Null when none was
     * recorded, and the card then draws no row for it.
     */
    val heartRateAvg: Int? = null,
    /** The highest heart rate over the workout, in beats per minute, beside [heartRateAvg]. */
    val heartRateMax: Int? = null,
    val isSavingEffort: Boolean = false,
    val templateName: String? = null,
    val templateCategory: TemplateCategory? = null,
    val isSavingTemplate: Boolean = false,
    val templateNameTaken: Boolean = false,
    val nameDraft: String? = null,
    val isSavingName: Boolean = false,
    val isConfirmingDelete: Boolean = false,
    val isDeleting: Boolean = false,
    val isDeleted: Boolean = false,
    val isLoading: Boolean = true,
    val message: SessionSummaryMessage? = null,
) {

    /** A session id that no longer resolves to a row. */
    val isMissing: Boolean get() = !isLoading && header == null

    /** How many muscle groups the session touched, for the fourth stat tile. */
    val musclesWorked: Int get() = muscles.size

    /** Whether there is anything to save as a template. */
    val canSaveAsTemplate: Boolean get() = exercises.isNotEmpty()
}

/** What the recap is for. */
enum class SessionSummaryMode {

    /** The payoff, shown the moment `FinishSessionUseCase` returns. */
    JUST_FINISHED,

    /** The same recap, opened from the session list. */
    HISTORICAL,
}

/**
 * The session's identity and the window it occupied.
 *
 * @param name what the user called it, or null for a session started empty and never named.
 * @param startedAt epoch millis UTC, the session's `createdAt`.
 * @param finishedAt epoch millis UTC, when it was closed out.
 * @param isImported whether it came from Health Connect, which changes what deleting it says.
 */
@Immutable
data class SummaryHeader(
    val name: String?,
    val startedAt: Long,
    val finishedAt: Long,
    val isImported: Boolean = false,
)

/**
 * A record set during this session, and the exercise it was set on.
 *
 * @param exerciseName the exercise, or null when it is no longer in the catalogue.
 */
@Immutable
data class SummaryRecord(
    val record: PersonalRecord,
    val exerciseName: String?,
)

/**
 * One line of the per-exercise breakdown: what was done, and whether it was a best.
 *
 * @param sessionExerciseId the `session_exercise` row.
 * @param name the exercise, or null when it has been deleted from the catalogue since.
 * @param setCount completed sets only, matching every other figure on the screen.
 * @param lowestReps the fewest reps in any of those sets, or null for an exercise that logs no reps at all.
 * @param highestReps the most reps in any of them, or null on the same condition.
 * @param topWeight the heaviest load, in milligrams, or null for a bodyweight or cardio exercise.
 * @param timedSeconds how long the completed sets lasted, summed, in seconds.
 * @param distance how far they went, summed, in centimetres.
 * @param record the record worth naming among those this session set on this row — the first in headline order — or
 *   null.
 */
@Immutable
data class SummaryExerciseRow(
    val sessionExerciseId: Long,
    val name: String?,
    val setCount: Int,
    val lowestReps: Int?,
    val highestReps: Int?,
    val topWeight: Long?,
    val record: PersonalRecord? = null,
    val timedSeconds: Long = 0,
    val distance: Long = 0,
)

/** Something that happened and needs saying once. */
enum class SessionSummaryMessage {

    /** A note could not be written. */
    NOTES_SAVE_FAILED,

    /** The rating or the calories could not be written. */
    EFFORT_SAVE_FAILED,

    /** The name could not be written. */
    NAME_SAVE_FAILED,

    /** The template was written. */
    TEMPLATE_SAVED,

    /** The template could not be written. */
    TEMPLATE_SAVE_FAILED,

    /** The session could not be deleted. */
    DELETE_FAILED,
}
