package com.titan.core.domain.importer.stronglifts

/**
 * Exercises of StrongLifts' built-in library, by the name StrongLifts gives them, mapped to the row of Titan's seeded
 * catalogue each one is.
 */
internal val STRONGLIFTS_CATALOGUE_NAMES: Map<String, String> = mapOf(
    "Squat" to "Barbell Squat",
    "Bench Press" to "Barbell Bench Press - Medium Grip",
    "Barbell Row" to "Bent Over Barbell Row",
    "Overhead Press" to "Standing Military Press",
    "Deadlift" to "Barbell Deadlift",
    "Front Squat" to "Front Barbell Squat",
    "Incline Bench Press" to "Barbell Incline Bench Press - Medium Grip",
    "Close-Grip Bench Press" to "Close-Grip Barbell Bench Press",
    "Chinups" to "Chin-Up",
)

/**
 * The lifts of [STRONGLIFTS_CATALOGUE_NAMES] that are done with a barbell although their name does not say so, as
 * StrongLifts names its program's lifts.
 */
internal val STRONGLIFTS_BARBELL_LIFTS: Set<String> = setOf(
    "Squat",
    "Bench Press",
    "Overhead Press",
    "Deadlift",
    "Front Squat",
    "Incline Bench Press",
    "Close-Grip Bench Press",
)
