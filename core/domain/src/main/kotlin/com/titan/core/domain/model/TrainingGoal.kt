package com.titan.core.domain.model

/** What the user says they are training for, chosen during onboarding. */
enum class TrainingGoal {

    STRENGTH,

    HYPERTROPHY,

    ENDURANCE,

    /** The user's own programme. */
    CUSTOM,
}
