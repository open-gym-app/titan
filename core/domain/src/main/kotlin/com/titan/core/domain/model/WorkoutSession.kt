package com.titan.core.domain.model

/**
 * @property name what the user calls this session, e.g. "Push Day - Upper".
 * @property calories what the workout burned, in kilocalories.
 * @property caloriesSource where [calories] came from: an estimate, the user, an imported file or Health Connect.
 * @property rating how the workout went as a whole, from 1 (rough) to 5 (great).
 * @property healthConnectId the Health Connect record this session was imported from, or null for one logged in Titan.
 * @property healthConnectActivity what Health Connect said an imported session was, or null for one logged in Titan,
 *   whose activity is worked out from its exercises instead ([WorkoutActivity.of]).
 * @property heartRateAvg the average heart rate over the session, in beats per minute, read from what a watch or
 *   another app recorded in Health Connect over the session's span.
 * @property heartRateMax the highest heart rate over the same span, in beats per minute, beside [heartRateAvg]: both
 *   come from one read, and neither is ever typed.
 * @property importedFromFile whether the session came from another app's export file
 *   ([com.titan.core.domain.usecase.ImportHistoryUseCase]).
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

    /** Whether a figure read from Health Connect may take the place of what is stored. */
    val acceptsMeasuredCalories: Boolean
        get() = when (caloriesSource) {
            CalorieSource.ESTIMATE, CalorieSource.HEALTH_CONNECT -> true
            CalorieSource.USER -> false
            CalorieSource.IMPORT, null -> calories == null
        }

    /** Whether this session came from Health Connect. */
    val isImported: Boolean get() = healthConnectId != null

    companion object {

        /** A name as typed, turned into a name as stored: trimmed, and blank collapsed to `null`. */
        fun normalizeName(raw: String?): String? = raw?.trim()?.takeIf(String::isNotEmpty)
    }
}
