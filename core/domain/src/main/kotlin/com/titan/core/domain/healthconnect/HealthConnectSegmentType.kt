package com.titan.core.domain.healthconnect

import com.titan.core.domain.model.Discipline
import com.titan.core.domain.model.WorkoutActivity

/**
 * The Health Connect segment types a set can be written as, named as Health Connect names them.
 *
 * ### Told from the exercise's name
 *
 * The catalogue has no column for this and needs none: a segment's type is a label on the set,
 * worked out each time it is written, so nothing has to be migrated or backed up, and an exercise
 * the user created is matched like any other. An exercise renamed beyond recognition, and every
 * exercise with no match, is [OTHER_WORKOUT]. A cardio exercise is told by
 * [com.titan.core.domain.model.Exercise.workoutActivity] first, which survives a rename.
 *
 * The rules are tried in order and are strict on purpose: the generic type says less, a wrong one
 * says something false.
 */
enum class HealthConnectSegmentType {
    ARM_CURL,
    BACK_EXTENSION,
    BENCH_PRESS,
    BIKING,
    BIKING_STATIONARY,
    BURPEE,
    CRUNCH,
    DEADLIFT,
    DUMBBELL_FRONT_RAISE,
    DUMBBELL_LATERAL_RAISE,
    DUMBBELL_ROW,
    ELLIPTICAL,
    FRONT_RAISE,
    HIP_THRUST,
    JUMPING_JACK,
    JUMP_ROPE,
    KETTLEBELL_SWING,
    LATERAL_RAISE,
    LAT_PULL_DOWN,
    LEG_CURL,
    LEG_EXTENSION,
    LEG_PRESS,
    LEG_RAISE,
    LUNGE,
    MOUNTAIN_CLIMBER,
    PILATES,
    PLANK,
    PULL_UP,
    ROWING_MACHINE,
    RUNNING,
    RUNNING_TREADMILL,
    SHOULDER_PRESS,
    SIT_UP,
    SQUAT,
    STAIR_CLIMBING,
    STRETCHING,
    SWIMMING_POOL,
    WALKING,
    YOGA,
    OTHER_WORKOUT,
    ;

    companion object {

        fun of(performed: PerformedSet): HealthConnectSegmentType {
            val name = performed.exerciseName.lowercase()
            return performed.activity?.let { ofActivity(it, name) }
                ?: STRETCHING.takeIf { performed.discipline == Discipline.STRETCHING }
                ?: NAME_RULES.firstOrNull { (_, pattern) -> pattern.containsMatchIn(name) }?.first
                ?: OTHER_WORKOUT
        }

        private fun ofActivity(
            activity: WorkoutActivity,
            name: String,
        ): HealthConnectSegmentType? =
            when (activity) {
                WorkoutActivity.RUNNING -> if ("treadmill" in name) RUNNING_TREADMILL else RUNNING
                WorkoutActivity.WALKING, WorkoutActivity.HIKING -> WALKING
                WorkoutActivity.BIKING -> if (STATIONARY.containsMatchIn(name)) BIKING_STATIONARY else BIKING
                WorkoutActivity.ROWING -> ROWING_MACHINE
                WorkoutActivity.ELLIPTICAL -> ELLIPTICAL
                WorkoutActivity.STAIR_CLIMBING -> STAIR_CLIMBING
                WorkoutActivity.SWIMMING -> SWIMMING_POOL
                WorkoutActivity.YOGA -> YOGA
                WorkoutActivity.PILATES -> PILATES
                WorkoutActivity.STRETCHING -> STRETCHING
                else -> null
            }

        private val STATIONARY = Regex("stationary|recumbent|spin")

        private val NAME_RULES: List<Pair<HealthConnectSegmentType, Regex>> = listOf(
            // First, because each names another movement inside its own: an upright row is a
            // shoulder lift, a rear lateral raise a rear-delt fly, a calf press on the leg press
            // machine a calf raise, a squat jerk an overhead lift, and a Turkish get-up or a
            // step-up with a knee raise neither a lunge, a squat nor a leg raise.
            OTHER_WORKOUT to
                "\\bupright rows?\\b|\\brear lateral\\b|\\bcalf\\b|\\bjerk\\b|\\bturkish get-up|\\bstep-ups?\\b",
            LEG_CURL to "\\b(leg|hamstring) curls?\\b",
            LEG_EXTENSION to "\\bleg extensions?\\b",
            LEG_PRESS to "\\bleg press",
            LEG_RAISE to "\\b(leg|knee) raises?\\b",
            BENCH_PRESS to "\\bbench press",
            SHOULDER_PRESS to "\\b(shoulder|military|overhead) press",
            LAT_PULL_DOWN to "pull[- ]?downs?\\b",
            PULL_UP to "\\b(pull|chin)[- ]?ups?\\b",
            DEADLIFT to "dead[- ]?lift",
            SQUAT to "\\bsquats?\\b",
            LUNGE to "\\blunges?\\b",
            HIP_THRUST to "\\bhip thrusts?\\b",
            DUMBBELL_LATERAL_RAISE to "\\bdumbbell\\b.*\\b(lateral|side lateral) raises?\\b",
            LATERAL_RAISE to "\\blateral raises?\\b",
            DUMBBELL_FRONT_RAISE to "\\bfront dumbbell raises?\\b|\\bdumbbell\\b.*\\bfront raises?\\b",
            FRONT_RAISE to "\\bfront\\b.*\\braises?\\b",
            DUMBBELL_ROW to "\\bdumbbell\\b.*\\brows?\\b",
            // After the leg curls; a wrist curl is not an arm curl.
            ARM_CURL to "\\b(bicep|biceps|barbell|dumbbell|hammer|preacher|concentration|cable) curls?\\b",
            BACK_EXTENSION to "\\b(back extensions?|hyperextensions?)\\b",
            SIT_UP to "\\bsit[- ]?ups?\\b",
            CRUNCH to "\\bcrunch",
            PLANK to "\\bplank\\b",
            BURPEE to "\\bburpee",
            MOUNTAIN_CLIMBER to "\\bmountain climbers?\\b",
            JUMPING_JACK to "\\bjumping jacks?\\b",
            JUMP_ROPE to "\\b(jump rope|rope jumping|skipping rope)\\b",
            KETTLEBELL_SWING to "\\bkettlebell\\b.*\\bswings?\\b",
        ).map { (type, pattern) -> type to Regex(pattern) }
    }
}
