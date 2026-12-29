package com.titan.core.domain.model

/** How much of the user's own work is on the device, counted per thing they would recognise. */
data class DataFootprint(
    /** Logged workouts, finished or still in progress. */
    val sessions: Int = 0,

    /** Individual sets across every session. */
    val sets: Int = 0,

    /** Saved workout templates. */
    val templates: Int = 0,

    /** Recorded personal records. */
    val personalRecords: Int = 0,

    /** Exercises the user added themselves; the seeded catalogue is not counted. */
    val customExercises: Int = 0,

    /** Logged body measurement entries. */
    val bodyMeasurements: Int = 0,

    /** Progress photos. */
    val progressPhotos: Int = 0,

    /**
     * When the oldest session on the device was started, epoch milliseconds UTC, or null when nothing has been logged.
     */
    val firstSessionAt: Long? = null,

    /** How much space the database file itself takes, in bytes. */
    val databaseBytes: Long = 0,
) {
    init {
        require(sessions >= 0 && sets >= 0 && templates >= 0) {
            "a footprint cannot be negative, was $this"
        }
        require(personalRecords >= 0 && customExercises >= 0 && bodyMeasurements >= 0 && progressPhotos >= 0) {
            "a footprint cannot be negative, was $this"
        }
        require(databaseBytes >= 0) { "a database cannot occupy negative space, was $databaseBytes" }
    }

    /** Whether there is any history of the user's to lose. */
    val isEmpty: Boolean
        get() = sessions == 0 && sets == 0 && templates == 0 &&
            personalRecords == 0 && customExercises == 0 && bodyMeasurements == 0

    /** Whether "Delete all data" would erase nothing of the user's: no history and no photos. */
    val nothingToDelete: Boolean get() = isEmpty && progressPhotos == 0
}
