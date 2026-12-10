package com.titan.core.domain.model

/**
 * Where a workout's calorie figure came from, stored beside it in `workout_session.calories_source`.
 *
 * The recap labels an estimate as one, and a figure read from Health Connect as that: a figure the
 * user typed from their watch is theirs and is shown as it is. Without this the three read the
 * same, since the column holds a number either way.
 *
 * It also decides which figure a measurement may take the place of — see
 * [WorkoutSession.acceptsMeasuredCalories]: an estimate is a guess and gives way to one, and a
 * figure the user gave is never touched.
 *
 * A session with no figure has no source either, with one exception: calories the user cleared on
 * the recap keep [USER] with no figure beside them, which is their word that the workout was not
 * measured. A finished session a version 1 install or backup holds without a figure is given [USER]
 * on its way in, since version 1 cleared a figure without a trace and the empty field may be the
 * user's. A figure stored before this marker existed — a version 1 install, a version 1 backup —
 * has none: **null reads as unknown**, never as an estimate, so nothing the user may have typed is
 * ever labelled as a guess or replaced. A name this build does not know reads back as null too, as
 * every enum column does.
 *
 * Persisted by name; `PersistedEnumTest` pins the names.
 */
enum class CalorieSource {

    /**
     * [com.titan.core.domain.stats.CalorieEstimate]'s figure, written by
     * [com.titan.core.domain.usecase.FinishSessionUseCase] when the session had none.
     */
    ESTIMATE,

    /**
     * Typed in by the user on the recap, through [com.titan.core.domain.usecase.RecordSessionEffortUseCase]
     * — or cleared there, which leaves this with no figure.
     */
    USER,

    /** Read from another app's export file by [com.titan.core.domain.usecase.ImportHistoryUseCase]. */
    IMPORT,

    /**
     * Read from the records another app — a watch, most often — wrote to Health Connect, by
     * [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase] or
     * [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase]. See
     * [com.titan.core.domain.healthconnect.MeasuredCalories] for which app's figure that is.
     *
     * Its own value rather than [IMPORT], because it behaves differently in two ways. It is never
     * written back to Health Connect: it is there already, under the app that measured it, and a
     * copy under Titan's name would be the same energy twice in the day's total. And it is read
     * again each time the recap comes on screen, since a watch can sync more of a workout later;
     * a figure from a file is final.
     */
    HEALTH_CONNECT,
}
