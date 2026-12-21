package com.titan.core.domain.model

/**
 * The way a pet grows from [PetStage.ADULT] on: what its training in the weeks before that stage
 * was mostly made of. **Cosmetic**: a branch changes the form a pet is drawn and named as, and
 * nothing reads it to compute a stat, power, XP or a drop.
 *
 * Decided once, by [com.titan.core.domain.gamification.PetBranchRules], in the transaction that
 * carries the pet into [PetStage.ADULT], and stored on the pet row; a form is never derived from
 * live data, so a pet does not change branch when its training does.
 *
 * @property key the stable id the pet row stores and a form key ends with. **Part of the storage
 *   contract**, pinned by a test.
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

        /** The branch [key] names, or **null** for one this build does not know. */
        fun fromKey(key: String?): PetBranch? = entries.firstOrNull { it.key == key }
    }
}
