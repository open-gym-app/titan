package com.titan.core.domain.model

/** What a saved template trains, rendered as the chip on a template row. */
enum class TemplateCategory {

    STRENGTH,

    HYPERTROPHY,

    ENDURANCE,

    /** Stretching, prehab and warm-up work. */
    MOBILITY,

    /** Trains a bit of everything, and is the answer for a template that resists the rest. */
    GENERAL,
}
