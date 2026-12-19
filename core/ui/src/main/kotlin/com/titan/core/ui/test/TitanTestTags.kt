package com.titan.core.ui.test

/** The handful of nodes an out-of-process test is allowed to address by name. */
object TitanTestTags {

    /** A bottom-bar tab, by its `TopLevelDestination` name — `bottomBar:SESSIONS`. */
    fun bottomBarItem(destinationName: String): String = "bottomBar:$destinationName"

    /** The Sessions tab's history list. */
    const val SESSIONS_HISTORY_LIST = "sessions:historyList"

    /** The Stats hub's scrolling column: present as soon as the screen is composed. */
    const val STATS_OVERVIEW = "stats:overview"

    /** The volume hero. */
    const val STATS_VOLUME_HERO = "stats:volumeHero"

    /** The explore row that opens the exercise progression screen. */
    const val STATS_EXPLORE_EXERCISE = "stats:explore:exercise"

    /** The exercise chooser the progression screen opens on when no lift was named. */
    const val EXERCISE_CHOOSER = "exercise:chooser"

    /** The progression chart itself. */
    const val EXERCISE_PROGRESSION_CHART = "exercise:progressionChart"

    /** One day of the training calendar's month grid. */
    const val CALENDAR_DAY = "calendar:day"
}
