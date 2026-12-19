package com.titan.benchmark

/** The app under test, as this module can address it: a package name and a handful of resource ids. */
internal object TargetApp {

    /** `:app`'s `applicationId`. */
    const val PACKAGE_NAME = "app.titan.gym"

    /** The seeding provider's authority. */
    const val SEED_AUTHORITY = "$PACKAGE_NAME.benchmark.seed"

    /** Mirrors `BenchmarkSeedProvider.METHOD_SEED`. */
    const val SEED_METHOD = "seed"

    /** Mirrors `BenchmarkSeedProvider.RESULT_SET_COUNT`. */
    const val SEED_RESULT_SET_COUNT = "setCount"

    /** `TitanTestTags.bottomBarItem(TopLevelDestination.SESSIONS.name)`. */
    const val SESSIONS_TAB = "bottomBar:SESSIONS"

    /** `TitanTestTags.bottomBarItem(TopLevelDestination.STATS.name)`. */
    const val STATS_TAB = "bottomBar:STATS"

    /** `TitanTestTags.SESSIONS_HISTORY_LIST`. */
    const val SESSIONS_HISTORY_LIST = "sessions:historyList"

    /** `TitanTestTags.STATS_OVERVIEW`. */
    const val STATS_OVERVIEW = "stats:overview"

    /** `TitanTestTags.STATS_VOLUME_HERO`. */
    const val STATS_VOLUME_HERO = "stats:volumeHero"

    /** `TitanTestTags.STATS_EXPLORE_EXERCISE`. */
    const val STATS_EXPLORE_EXERCISE = "stats:explore:exercise"

    /** `TitanTestTags.EXERCISE_CHOOSER`. */
    const val EXERCISE_CHOOSER = "exercise:chooser"

    /** `TitanTestTags.EXERCISE_PROGRESSION_CHART`. */
    const val EXERCISE_PROGRESSION_CHART = "exercise:progressionChart"

    /**
     * How the seeded catalogue names its lifts — `Exercise 0` through `Exercise 19`, from
     * `WorkoutHistoryFixture.seedExercises`.
     */
    const val SEEDED_EXERCISE_PREFIX = "Exercise "

    /** How long to wait for a screen before giving up. */
    const val UI_TIMEOUT_MS = 10_000L
}
