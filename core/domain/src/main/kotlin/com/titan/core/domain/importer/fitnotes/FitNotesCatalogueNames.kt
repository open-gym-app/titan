package com.titan.core.domain.importer.fitnotes

/**
 * The exercises FitNotes puts in a new install's library, by the name FitNotes gives them, mapped to the row of Titan's
 * seeded catalogue each one is.
 */
internal val FITNOTES_CATALOGUE_NAMES: Map<String, String> = mapOf(
    // Shoulders
    "Overhead Press" to "Standing Military Press",
    "Lateral Dumbbell Raise" to "Side Lateral Raise",
    "Seated Dumbbell Lateral Raise" to "Seated Side Lateral Raise",
    "Cable Face Pull" to "Face Pull",
    "Smith Machine Overhead Press" to "Smith Machine Overhead Shoulder Press",
    // Triceps
    "V-Bar Push Down" to "Triceps Pushdown - V-Bar Attachment",
    "Rope Push Down" to "Triceps Pushdown - Rope Attachment",
    "Parallel Bar Triceps Dip" to "Dips - Triceps Version",
    "Ring Dip" to "Ring Dips",
    // Biceps
    "Dumbbell Curl" to "Dumbbell Bicep Curl",
    "Seated Incline Dumbbell Curl" to "Incline Dumbbell Curl",
    "Seated Machine Curl" to "Machine Bicep Curl",
    "Dumbbell Hammer Curl" to "Hammer Curls",
    "Cable Curl" to "Standing Biceps Cable Curl",
    "EZ-Bar Preacher Curl" to "Preacher Curl",
    "Dumbbell Concentration Curl" to "Concentration Curls",
    // Chest
    "Flat Barbell Bench Press" to "Barbell Bench Press - Medium Grip",
    "Flat Dumbbell Bench Press" to "Dumbbell Bench Press",
    "Incline Barbell Bench Press" to "Barbell Incline Bench Press - Medium Grip",
    "Incline Dumbbell Bench Press" to "Incline Dumbbell Press",
    "Flat Dumbbell Fly" to "Dumbbell Flyes",
    "Incline Dumbbell Fly" to "Incline Dumbbell Flyes",
    "Seated Machine Fly" to "Butterfly",
    // Back
    "Deadlift" to "Barbell Deadlift",
    "Pull Up" to "Pullups",
    "Dumbbell Row" to "One-Arm Dumbbell Row",
    "Barbell Row" to "Bent Over Barbell Row",
    "Lat Pulldown" to "Wide-Grip Lat Pulldown",
    "Seated Cable Row" to "Seated Cable Rows",
    "Straight-Arm Cable Pushdown" to "Straight-Arm Pulldown",
    "Rack Pull" to "Rack Pulls",
    // Legs
    "Barbell Front Squat" to "Front Barbell Squat",
    "Leg Extension Machine" to "Leg Extensions",
    "Seated Leg Curl Machine" to "Seated Leg Curl",
    "Lying Leg Curl Machine" to "Lying Leg Curls",
    "Standing Calf Raise Machine" to "Standing Calf Raises",
    "Seated Calf Raise Machine" to "Seated Calf Raise",
    "Donkey Calf Raise" to "Donkey Calf Raises",
    "Barbell Calf Raise" to "Standing Barbell Calf Raise",
    "Stiff-Legged Deadlift" to "Stiff-Legged Barbell Deadlift",
    // Abs
    "Ab-Wheel Rollout" to "Ab Roller",
    "Crunch" to "Crunches",
    "Crunch Machine" to "Ab Crunch Machine",
    // Cardio
    "Cycling" to "Bicycling",
    "Stationary Bike" to "Bicycling, Stationary",
    "Rowing Machine" to "Rowing, Stationary",
)
