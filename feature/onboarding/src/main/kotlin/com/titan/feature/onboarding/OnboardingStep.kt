package com.titan.feature.onboarding

/** The questions first launch asks, in the order it asks them. */
enum class OnboardingStep {

    /** What this app is, before it asks for anything. */
    WELCOME,

    /** The training goal — the rep range a next-load suggestion targets. */
    GOAL,

    /** The fitness level — how fast a next-load suggestion progresses, asked as how long the user has trained. */
    LEVEL,

    /** Kilograms or pounds — the one answer that changes every number the user later reads. */
    UNITS,

    /** The answers, read back, and the way out into the app. */
    READY,
    ;

    /** Which step this is, counting from one, for `STEP 2 OF 5`. */
    val number: Int get() = ordinal + 1

    /** The last step is the one that finishes onboarding. */
    val isLast: Boolean get() = this == entries.last()

    /** Whether the step can be skipped. */
    val isSkippable: Boolean get() = !isLast

    /** The next step, or null on the last one. */
    fun next(): OnboardingStep? = entries.getOrNull(ordinal + 1)

    /** The previous step, or null on the first. */
    fun previous(): OnboardingStep? = entries.getOrNull(ordinal - 1)

    companion object {

        /** How many steps the flow has, for the counter and the progress rail. */
        val COUNT: Int = entries.size

        /** Where the flow opens. */
        val FIRST: OnboardingStep = entries.first()
    }
}
