package com.titan.core.domain.importer.jefit

/**
 * Exercises of JEFIT's built-in library, by the name JEFIT gives them, mapped to the row of Titan's seeded catalogue
 * each one is.
 */
internal val JEFIT_CATALOGUE_NAMES: Map<String, String> = mapOf(
    // Barbell
    "Barbell Bench Press" to "Barbell Bench Press - Medium Grip",
    "Barbell Bench Press (Close Grip)" to "Close-Grip Barbell Bench Press",
    "Barbell Incline Bench Press" to "Barbell Incline Bench Press - Medium Grip",
    "Barbell Bent Over Row" to "Bent Over Barbell Row",
    "Barbell Military Press" to "Standing Military Press",
    "Barbell Push Press" to "Push Press",
    "Barbell Romanian Deadlift" to "Romanian Deadlift",
    "Barbell Preacher Curl" to "Preacher Curl",
    "Barbell Standing Calf Raise" to "Standing Barbell Calf Raise",
    // Dumbbell
    "Dumbbell Incline Bench Press" to "Incline Dumbbell Press",
    "Dumbbell Fly" to "Dumbbell Flyes",
    "Dumbbell Seated Shoulder Press" to "Dumbbell Shoulder Press",
    "Dumbbell Lateral Raise" to "Side Lateral Raise",
    "Dumbbell Upright Row" to "Standing Dumbbell Upright Row",
    "Dumbbell One-Arm Row" to "One-Arm Dumbbell Row",
    "Dumbbell Bent-Over Row" to "Bent Over Two-Dumbbell Row",
    "Dumbbell Straight Arm Pullover" to "Straight-Arm Dumbbell Pullover",
    "Dumbbell Alternating Bicep Curl" to "Dumbbell Alternate Bicep Curl",
    "Dumbbell Hammer Curl" to "Hammer Curls",
    "Dumbbell Alternating Hammer Curl" to "Alternate Hammer Curl",
    "Dumbbell Incline Curl" to "Incline Dumbbell Curl",
    "Dumbbell Reverse Bicep Curl" to "Standing Dumbbell Reverse Curl",
    "Dumbbell Tricep Kickback" to "Tricep Dumbbell Kickback",
    "Dumbbell Lunge" to "Dumbbell Lunges",
    "Dumbbell Step-Up" to "Dumbbell Step Ups",
    "Dumbbell Stiff-Leg Deadlift" to "Stiff-Legged Dumbbell Deadlift",
    "Dumbbell Standing Calf Raise" to "Standing Dumbbell Calf Raise",
    // Cable
    "Cable Cross-Over" to "Cable Crossover",
    "Cable Incline Fly" to "Incline Cable Flye",
    "Cable Lat Pulldown (Wide Grip)" to "Wide-Grip Lat Pulldown",
    "Cable Seated Row" to "Seated Cable Rows",
    "Cable One-Arm Seated Row" to "Seated One-arm Cable Pulley Rows",
    "Cable Rope Face Pull" to "Face Pull",
    "Cable Bicep Curl" to "Standing Biceps Cable Curl",
    "Cable Rope Tricep Pushdown" to "Triceps Pushdown - Rope Attachment",
    "Cable Tricep Pushdown (Rope)" to "Triceps Pushdown - Rope Attachment",
    "Triceps Pushdown - Rope" to "Triceps Pushdown - Rope Attachment",
    "Cable Tricep Pushdown (V-Bar)" to "Triceps Pushdown - V-Bar Attachment",
    "Cable Tricep Pushdown (Reverse Grip)" to "Reverse Grip Triceps Pushdown",
    "Cable Rope Overhead Tricep Extension" to "Cable Rope Overhead Triceps Extension",
    // Machine
    "Machine Fly" to "Butterfly",
    "Machine Reverse Fly" to "Reverse Machine Flyes",
    "Machine Leg Press" to "Leg Press",
    "Machine Leg Extension" to "Leg Extensions",
    "Machine Single-Leg Extension" to "Single-Leg Leg Extension",
    "Machine Seated Leg Curl" to "Seated Leg Curl",
    "Machine Leg Curl (Prone)" to "Lying Leg Curls",
    "Machine Hip Abduction" to "Thigh Abductor",
    "Machine Hip Adduction" to "Thigh Adductor",
    "Machine Seated Calf Raise" to "Seated Calf Raise",
    "Calf Press On Leg Press" to "Calf Press On The Leg Press Machine",
    "Machine Ab Crunch" to "Ab Crunch Machine",
    // Bodyweight
    "Pull-Up" to "Pullups",
    "Push-Up" to "Pushups",
    "Bench Dip" to "Bench Dips",
    "Crunch" to "Crunches",
    // Kettlebell
    "Kettlebell Goblet Squat" to "Goblet Squat",
    // Cardio
    "Treadmill Running" to "Running, Treadmill",
)
