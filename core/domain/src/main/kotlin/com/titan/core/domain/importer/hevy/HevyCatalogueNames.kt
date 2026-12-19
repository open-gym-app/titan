package com.titan.core.domain.importer.hevy

import com.titan.core.domain.importer.SUFFIXED_CATALOGUE_NAMES

/** Hevy's built-in exercise names that are known to be a row of Titan's seeded catalogue under another name. */
internal val HEVY_CATALOGUE_NAMES: Map<String, String> = SUFFIXED_CATALOGUE_NAMES + mapOf(
    // Barbell
    "Front Squat" to "Front Barbell Squat",
    "Zercher Squat" to "Zercher Squats",
    "Rack Pull" to "Rack Pulls",
    "Straight Leg Deadlift" to "Stiff-Legged Barbell Deadlift",
    "Deadlift (Trap bar)" to "Trap Bar Deadlift",
    "Glute Bridge (Barbell)" to "Barbell Glute Bridge",
    "EZ Bar Biceps Curl" to "EZ-Bar Curl",
    "Seated Wrist Curl (Barbell)" to "Seated Palm-Up Barbell Wrist Curl",
    "Seated Wrist Extension (Barbell)" to "Seated Palms-Down Barbell Wrist Curl",
    // Dumbbell
    "Dumbbell Row" to "One-Arm Dumbbell Row",
    "Chest Supported Incline Row (Dumbbell)" to "Dumbbell Incline Row",
    "Rear Delt Reverse Fly (Dumbbell)" to "Reverse Flyes",
    "Decline Chest Fly (Dumbbell)" to "Decline Dumbbell Flyes",
    "Seated Lateral Raise (Dumbbell)" to "Seated Side Lateral Raise",
    "Seated Incline Curl (Dumbbell)" to "Incline Dumbbell Curl",
    "Seated Incline Hammer Curl (Dumbbell)" to "Incline Hammer Curls",
    "Concentration Curl" to "Concentration Curls",
    "Seated Palms Up Wrist Curl" to "Seated Dumbbell Palms-Up Wrist Curl",
    "Triceps Kickback (Dumbbell)" to "Tricep Dumbbell Kickback",
    "Floor Press (Dumbbell)" to "Dumbbell Floor Press",
    "Dumbbell Step Up" to "Dumbbell Step Ups",
    // Cable
    "Seated Cable Row - V Grip (Cable)" to "Seated Cable Rows",
    "Triceps Rope Pushdown" to "Triceps Pushdown - Rope Attachment",
    "Cable Fly Crossovers" to "Cable Crossover",
    "Low Cable Fly Crossovers" to "Low Cable Crossover",
    "Rear Delt Reverse Fly (Cable)" to "Cable Rear Delt Fly",
    "Reverse Grip Lat Pulldown (Cable)" to "Underhand Cable Pulldowns",
    "Straight Arm Lat Pulldown (Cable)" to "Straight-Arm Pulldown",
    "Reverse Curl (Cable)" to "Reverse Cable Curl",
    "Shrug (Cable)" to "Cable Shrugs",
    // Machine
    "Chest Press (Machine)" to "Machine Bench Press",
    "Seated Shoulder Press (Machine)" to "Machine Shoulder (Military) Press",
    "Butterfly (Pec Deck)" to "Butterfly",
    "Rear Delt Reverse Fly (Machine)" to "Reverse Machine Flyes",
    "Hip Abduction (Machine)" to "Thigh Abductor",
    "Hip Adduction (Machine)" to "Thigh Adductor",
    "Seated Dip Machine" to "Dip Machine",
    "Knee Raise Parallel Bars" to "Knee/Hip Raise On Parallel Bars",
    "Rowing Machine" to "Rowing, Stationary",
    // Smith machine
    "Bent Over Row (Smith Machine)" to "Smith Machine Bent Over Row",
    "Decline Bench Press (Smith Machine)" to "Smith Machine Decline Press",
    "Standing Calf Raise (Smith)" to "Smith Machine Calf Raise",
    // Bodyweight and other kit
    "Back Extension (Hyperextension)" to "Hyperextensions (Back Extensions)",
    "Incline Push Ups" to "Incline Push-Up",
    "Walking Lunge" to "Bodyweight Walking Lunge",
    "Glute Bridge" to "Butt Lift (Bridge)",
    "Plate Front Raise" to "Front Plate Raise",
    "Band Pullaparts" to "Band Pull Apart",
    "Lateral Raise (Band)" to "Lateral Raise - With Bands",
)
