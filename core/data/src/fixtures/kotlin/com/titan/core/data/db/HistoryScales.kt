package com.titan.core.data.db

/** The two histories this project measures itself against, written down once. */
object HistoryScales {

    /** The scale the app commits to: 1,000 sessions, 50,000 sets. */
    val TARGET = HistorySpec(
        sessionCount = 1_000,
        exercisesPerSession = 5,
        setsPerExercise = 10,
    )

    /** Ten times the sessions. */
    val STRESS = HistorySpec(
        sessionCount = 10_000,
        exercisesPerSession = 3,
        setsPerExercise = 4,
    )
}
