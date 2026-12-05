package com.titan.core.domain.model

/**
 * Where a workout's calorie figure came from, stored beside it in `workout_session.calories_source`.
 *
 * The recap labels an estimate as one, and only an estimate: a figure the user typed from their
 * watch is theirs and is shown as it is. Without this the two read the same, since the column
 * holds a number either way.
 *
 * A session with no figure has no source either, and a figure stored before this marker existed —
 * a version 1 install, a version 1 backup — has none: **null reads as unknown**, never as an
 * estimate, so nothing the user may have typed is ever labelled as a guess. A name this build does
 * not know reads back as null too, as every enum column does.
 *
 * Persisted by name; `PersistedEnumTest` pins the names.
 */
enum class CalorieSource {

    /**
     * [com.titan.core.domain.stats.CalorieEstimate]'s figure, written by
     * [com.titan.core.domain.usecase.FinishSessionUseCase] when the session had none.
     */
    ESTIMATE,

    /** Typed in by the user on the recap, through [com.titan.core.domain.usecase.RecordSessionEffortUseCase]. */
    USER,

    /** Read from another app's export file by [com.titan.core.domain.usecase.ImportHistoryUseCase]. */
    IMPORT,
}
