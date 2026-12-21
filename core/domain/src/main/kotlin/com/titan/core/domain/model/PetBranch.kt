package com.titan.core.domain.model

/**
 * The way a pet grows from [PetStage.ADULT] on: what its training in the weeks before that stage was mostly made of.
 *
 * @property key the stable id the pet row stores and a form key ends with.
 */
enum class PetBranch(val key: String) {

    /** Lifting: strength training, weightlifting, calisthenics. */
    POWER("power"),

    /** Cardio: running, cycling, rowing, swimming and the rest, interval training included. */
    ENGINE("engine"),

    /** Mobility: stretching, yoga, pilates. */
    FLOW("flow"),
    ;

    companion object {

        /** The branch [key] names, or null for one this build does not know. */
        fun fromKey(key: String?): PetBranch? = entries.firstOrNull { it.key == key }
    }
}
