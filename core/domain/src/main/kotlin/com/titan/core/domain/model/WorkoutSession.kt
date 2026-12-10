package com.titan.core.domain.model

/**
 * @property name what the user calls this session, e.g. "Push Day - Upper". Seeded
 *   from the template's name when the session is started from one, and editable
 *   afterwards. Null - not `""` - for a session started empty, which has genuinely
 *   not been named yet; the UI falls back to a date-derived title in that case, and
 *   collapsing the two states into a default would make "unnamed" unrecoverable.
 * @property calories what the workout burned, in kilocalories. Estimated when the session is
 *   finished, if the user has not given a figure by then — see
 *   [com.titan.core.domain.stats.CalorieEstimate] — and replaced by what another app measured,
 *   read from Health Connect, or by what the user types on the recap. Null for a session with
 *   nothing to estimate from.
 * @property caloriesSource where [calories] came from: an estimate, the user, an imported file or
 *   Health Connect. Null when there is no figure, and also for a figure stored before the marker
 *   existed, which is unknown rather than an estimate — see [CalorieSource]. Set by whatever writes
 *   the figure, and cleared with it, except by the user, whose cleared figure keeps
 *   [CalorieSource.USER].
 * @property rating how the workout went as a whole, from 1 (rough) to 5 (great). A figure for
 *   the session rather than for any set, which is what RPE already is; null until the user gives
 *   one. Both are bounded by `SessionEffortValidator`, not by the schema.
 * @property healthConnectId the Health Connect record this session was imported from, or **null**
 *   for one logged in Titan. An imported session is a finished row with no exercises and no sets:
 *   what another app recorded is a type, a title and two times, and nothing in it says which
 *   lifts were done. It shows in the history and counts as a day trained, and earns nothing —
 *   it never passed through `FinishSessionUseCase`, so no cascade ran for it, and the lifetime
 *   counts the achievements and quests read leave it out. A history imported from a file
 *   replaces it with the workout that started at the same time, if the file has one. See
 *   [com.titan.core.domain.usecase.ImportFromHealthConnectUseCase] and
 *   [com.titan.core.domain.usecase.ImportHistoryUseCase].
 * @property healthConnectActivity what Health Connect said an imported session was, or **null**
 *   for one logged in Titan, whose activity is worked out from its exercises instead
 *   ([WorkoutActivity.of]). Stored because an imported session has no exercises to work it out
 *   from, and the import's duplicate check compares it.
 * @property heartRateAvg the average heart rate over the session, in beats per minute, read from
 *   what a watch or another app recorded in Health Connect over the session's span — see
 *   [com.titan.core.domain.usecase.ReadSessionFromHealthConnectUseCase]. Null when nothing was
 *   recorded, or never read. On the session rather than its sets, because a set has no start time
 *   to read a span from; `WorkoutSet.heartRateAvg` is a figure an imported file gave instead.
 * @property heartRateMax the highest heart rate over the same span, in beats per minute, beside
 *   [heartRateAvg]: both come from one read, and neither is ever typed. See [SessionHeartRate] for
 *   their bounds.
 * @property importedFromFile whether the session came from another app's export file
 *   ([com.titan.core.domain.usecase.ImportHistoryUseCase]) rather than being logged here. Such a
 *   session is otherwise a logged one in every way — its sets, records and XP are real — and the
 *   flag is kept for one question only: whether it goes to Health Connect. The app it came from
 *   may have written it there already, and a second copy under Titan's name would show the
 *   workout twice, so only sharing past workouts sends it, and only when the user ticks these in
 *   ([com.titan.core.domain.usecase.BackfillHealthConnectUseCase]); the sync that follows an edit
 *   never does ([com.titan.core.domain.usecase.SyncToHealthConnectUseCase]). False on every session
 *   stored before the flag existed, which reads as logged.
 */
data class WorkoutSession(
    val id: Long = 0,
    val templateId: Long? = null,
    val name: String? = null,
    val completedAt: Long? = null,
    val isInProgress: Boolean = true,
    val lastActiveAt: Long,
    val notes: String? = null,
    val calories: Int? = null,
    val rating: Int? = null,
    val createdAt: Long,
    val updatedAt: Long,
    val healthConnectId: String? = null,
    val healthConnectActivity: WorkoutActivity? = null,
    val caloriesSource: CalorieSource? = null,
    val heartRateAvg: Int? = null,
    val heartRateMax: Int? = null,
    val importedFromFile: Boolean = false,
) {

    /** Whether [calories] is [CalorieSource.ESTIMATE]'s figure, which the recap labels as one. */
    val isCaloriesEstimate: Boolean get() = calories != null && caloriesSource == CalorieSource.ESTIMATE

    /** Whether [calories] was read from Health Connect, which the recap says. */
    val isCaloriesFromHealthConnect: Boolean
        get() = calories != null && caloriesSource == CalorieSource.HEALTH_CONNECT

    /**
     * Whether a figure read from Health Connect may take the place of what is stored.
     *
     * Yes over an estimate, which is a guess a measurement improves on, and over an earlier figure
     * from Health Connect, which the app that measured it may since have completed. Yes over no
     * figure at all — a session with nothing to estimate from, or one imported without calories —
     * unless the user cleared it: their [CalorieSource.USER] with no figure says the workout was not
     * measured, and a figure that came back on every visit to the recap would overrule them. A
     * finished session from version 1 without a figure carries that marker too, as it may have
     * been cleared there (see [CalorieSource]).
     *
     * Never over anything else: a figure the user typed, one from an imported file, or one of
     * unknown origin, which may be the user's. `WorkoutSessionDao` holds the same rule in the
     * statement that stores a measurement, so a figure typed while Health Connect is being read
     * wins.
     */
    val acceptsMeasuredCalories: Boolean
        get() = when (caloriesSource) {
            CalorieSource.ESTIMATE, CalorieSource.HEALTH_CONNECT -> true
            CalorieSource.USER -> false
            CalorieSource.IMPORT, null -> calories == null
        }

    /** Whether this session came from Health Connect rather than being logged here. */
    val isImported: Boolean get() = healthConnectId != null

    companion object {

        /**
         * A name as typed, turned into a name as stored: trimmed, and blank collapsed to
         * `null`.
         *
         * The whole design rests on `null` and `""` being different states — `null` is what
         * the UI's date-derived fallback keys off — so a screen handing over an untouched
         * field must not persist a session titled with nothing at all.
         *
         * Here rather than in the one use case that first needed it, because the name is set
         * in three places now: before the session starts
         * ([com.titan.core.domain.usecase.StartSessionUseCase]), during it and after it
         * ([com.titan.core.domain.usecase.RenameSessionUseCase]). Three copies of one rule
         * is how a session ends up named `" "` from whichever screen forgot.
         */
        fun normalizeName(raw: String?): String? = raw?.trim()?.takeIf(String::isNotEmpty)
    }
}
