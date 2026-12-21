package com.titan.core.domain.model

/**
 * Where a workout's calorie figure came from, stored beside it in `workout_session.calories_source`. A name this build
 * does not know reads back as null too, as every enum column does. Persisted by name; `PersistedEnumTest` pins the
 * names.
 */
enum class CalorieSource {

    /**
     * [com.titan.core.domain.stats.CalorieEstimate]'s figure, written by
     * [com.titan.core.domain.usecase.FinishSessionUseCase] when the session had none.
     */
    ESTIMATE,

    /**
     * Typed in by the user on the recap, through [com.titan.core.domain.usecase.RecordSessionEffortUseCase] — or
     * cleared there, which leaves this with no figure.
     */
    USER,

    /** Read from another app's export file by [com.titan.core.domain.usecase.ImportHistoryUseCase]. */
    IMPORT,

    /**
     * Read from the records another app — a watch, most often — wrote to Health Connect, by
     * [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase] or
     * [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase].
     */
    HEALTH_CONNECT,
}
