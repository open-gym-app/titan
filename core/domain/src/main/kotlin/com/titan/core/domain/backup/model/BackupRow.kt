package com.titan.core.domain.backup.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One row of one exported table, as it is written to JSON. A `NOT NULL` column with no SQL default is a required key. */
sealed interface BackupRow

/** A row of `muscle_group`. */
@Serializable
data class MuscleGroupRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("icon") val icon: String? = null,
) : BackupRow

/** A row of `tag`: the six seeded system tags, and any the user added. */
@Serializable
data class TagRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("color") val color: String? = null,
    @SerialName("is_system") val isSystem: Boolean = false,
) : BackupRow

/**
 * A row of `exercise`: the seeded catalogue and the user's own movements alike. A name this build does not know reads
 * back as null, and is not refused.
 */
@Serializable
data class ExerciseRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("exercise_type") val exerciseType: String = "STRENGTH",
    @SerialName("discipline") val discipline: String? = null,
    @SerialName("equipment_type") val equipmentType: String? = null,
    @SerialName("machine_brand") val machineBrand: String? = null,
    @SerialName("mechanic_type") val mechanicType: String? = null,
    @SerialName("difficulty_level") val difficultyLevel: String? = null,
    @SerialName("is_unilateral") val isUnilateral: Boolean = false,
    @SerialName("default_rest") val defaultRest: Long? = null,
    @SerialName("notes") val notes: String? = null,
    @SerialName("instructions") val instructions: String? = null,
    @SerialName("is_custom") val isCustom: Boolean = false,
    @SerialName("icon") val icon: String? = null,
    @SerialName("workout_activity") val workoutActivity: String? = null,
) : BackupRow

/** A row of `exercise_muscle_group`. */
@Serializable
data class ExerciseMuscleGroupRow(
    @SerialName("exercise_id") val exerciseId: Long,
    @SerialName("muscle_group_id") val muscleGroupId: Long,
    @SerialName("is_primary") val isPrimary: Boolean = true,
) : BackupRow

/** A row of `exercise_tag`. */
@Serializable
data class ExerciseTagRow(
    @SerialName("exercise_id") val exerciseId: Long,
    @SerialName("tag_id") val tagId: Long,
) : BackupRow

/** A row of `workout_template`. */
@Serializable
data class WorkoutTemplateRow(
    @SerialName("id") val id: Long,
    @SerialName("name") val name: String,
    @SerialName("category") val category: String? = null,
    @SerialName("icon") val icon: String? = null,
) : BackupRow

/** A row of `template_exercise`: which movement, in what order, and in which superset. */
@Serializable
data class TemplateExerciseRow(
    @SerialName("id") val id: Long,
    @SerialName("template_id") val templateId: Long,
    @SerialName("exercise_id") val exerciseId: Long,
    @SerialName("position") val position: Int,
    @SerialName("superset_group") val supersetGroup: Int? = null,
    @SerialName("notes") val notes: String? = null,
) : BackupRow

/** A row of `template_set`: one planned set of one templated exercise. */
@Serializable
data class TemplateSetRow(
    @SerialName("id") val id: Long,
    @SerialName("template_exercise_id") val templateExerciseId: Long,
    @SerialName("set_number") val setNumber: Int,
    @SerialName("set_type") val setType: String = "NORMAL",
    @SerialName("reps") val reps: Int? = null,
    @SerialName("weight") val weight: Long? = null,
    @SerialName("duration") val duration: Long? = null,
    @SerialName("distance") val distance: Long? = null,
) : BackupRow

/**
 * A row of `workout_session`. [caloriesSource] is a `CalorieSource` name, or null. A name this build does not know
 * reads back as null, and is not refused.
 */
@Serializable
data class WorkoutSessionRow(
    @SerialName("id") val id: Long,
    @SerialName("template_id") val templateId: Long? = null,
    @SerialName("name") val name: String? = null,
    @SerialName("completed_at") val completedAt: Long? = null,
    @SerialName("is_in_progress") val isInProgress: Boolean = true,
    @SerialName("last_active_at") val lastActiveAt: Long,
    @SerialName("notes") val notes: String? = null,
    @SerialName("calories") val calories: Int? = null,
    @SerialName("rating") val rating: Int? = null,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("health_connect_id") val healthConnectId: String? = null,
    @SerialName("health_connect_activity") val healthConnectActivity: String? = null,
    @SerialName("calories_source") val caloriesSource: String? = null,
    @SerialName("heart_rate_avg") val heartRateAvg: Int? = null,
    @SerialName("heart_rate_max") val heartRateMax: Int? = null,
    @SerialName("imported_from_file") val importedFromFile: Boolean = false,
) : BackupRow

/** A row of `session_exercise`. */
@Serializable
data class SessionExerciseRow(
    @SerialName("id") val id: Long,
    @SerialName("session_id") val sessionId: Long,
    @SerialName("exercise_id") val exerciseId: Long,
    @SerialName("position") val position: Int,
    @SerialName("superset_group") val supersetGroup: Int? = null,
    @SerialName("template_exercise_id") val templateExerciseId: Long? = null,
    @SerialName("notes") val notes: String? = null,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
) : BackupRow

/**
 * A row of `workout_set`, the widest table in the schema and the one an export is mostly made of — 50,000 of these at
 * the scale `LargeHistoryBenchmarkTest` targets.
 */
@Serializable
data class WorkoutSetRow(
    @SerialName("id") val id: Long,
    @SerialName("session_exercise_id") val sessionExerciseId: Long,
    @SerialName("set_number") val setNumber: Int,
    @SerialName("reps") val reps: Int? = null,
    @SerialName("weight") val weight: Long? = null,
    @SerialName("duration") val duration: Long? = null,
    @SerialName("distance") val distance: Long? = null,
    @SerialName("heart_rate_avg") val heartRateAvg: Int? = null,
    @SerialName("heart_rate_max") val heartRateMax: Int? = null,
    @SerialName("elevation_gain") val elevationGain: Long? = null,
    @SerialName("steps") val steps: Int? = null,
    @SerialName("rest_after") val restAfter: Long? = null,
    @SerialName("rpe") val rpe: Int? = null,
    @SerialName("set_type") val setType: String = "NORMAL",
    @SerialName("completed_at") val completedAt: Long,
    @SerialName("is_completed") val isCompleted: Boolean = false,
    @SerialName("notes") val notes: String? = null,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
) : BackupRow

/** A row of `personal_record`. */
@Serializable
data class PersonalRecordRow(
    @SerialName("id") val id: Long,
    @SerialName("exercise_id") val exerciseId: Long,
    @SerialName("workout_set_id") val workoutSetId: Long,
    @SerialName("pr_type") val prType: String,
    @SerialName("weight") val weight: Long? = null,
    @SerialName("reps") val reps: Int? = null,
    @SerialName("distance") val distance: Long? = null,
    @SerialName("duration") val duration: Long? = null,
    @SerialName("estimated_1rm") val estimated1Rm: Long? = null,
    @SerialName("achieved_at") val achievedAt: Long,
) : BackupRow

/** A row of `body_measurement`. */
@Serializable
data class BodyMeasurementRow(
    @SerialName("id") val id: Long,
    @SerialName("weight") val weight: Long? = null,
    @SerialName("neck") val neck: Int? = null,
    @SerialName("shoulders") val shoulders: Int? = null,
    @SerialName("chest") val chest: Int? = null,
    @SerialName("waist") val waist: Int? = null,
    @SerialName("hips") val hips: Int? = null,
    @SerialName("arm") val arm: Int? = null,
    @SerialName("forearm") val forearm: Int? = null,
    @SerialName("thigh") val thigh: Int? = null,
    @SerialName("calf") val calf: Int? = null,
    @SerialName("body_fat") val bodyFat: Int? = null,
    @SerialName("notes") val notes: String? = null,
    @SerialName("created_at") val createdAt: Long,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("from_health_connect") val fromHealthConnect: Boolean = false,
) : BackupRow

/**
 * A row of `deleted_health_connect_session`: a session imported from Health Connect that the user deleted, by the
 * record id it was imported from and the moment it started.
 */
@Serializable
data class DeletedHealthConnectSessionRow(
    @SerialName("health_connect_id") val healthConnectId: String,
    @SerialName("started_at") val startedAt: Long,
) : BackupRow

/** A row of `session_xp_claim`: a marker with no payload, and its existence is the whole value. */
@Serializable
data class SessionXpClaimRow(@SerialName("session_id") val sessionId: Long) : BackupRow

/** A row of `session_loot_claim`: the same marker over the drop-table roll. */
@Serializable
data class SessionLootClaimRow(@SerialName("session_id") val sessionId: Long) : BackupRow

/** A row of `session_pet_claim`: the marker that a session has already grown the active pet. */
@Serializable
data class SessionPetClaimRow(@SerialName("session_id") val sessionId: Long) : BackupRow

/** The single row of `user_progress`, or no row at all before the first XP award. */
@Serializable
data class UserProgressRow(
    @SerialName("id") val id: Int,
    @SerialName("total_xp") val totalXp: Long,
    @SerialName("current_level") val currentLevel: Int,
    @SerialName("current_streak") val currentStreak: Int,
    @SerialName("longest_streak") val longestStreak: Int,
    @SerialName("last_counted_at") val lastCountedAt: Long? = null,
    @SerialName("week_sessions") val weekSessions: Int? = null,
    @SerialName("week_goal_met") val weekGoalMet: Boolean = false,
    @SerialName("protection_remaining") val protectionRemaining: Int,
    @SerialName("protection_period") val protectionPeriod: String? = null,
    @SerialName("protection_consumed_at") val protectionConsumedAt: Long? = null,
) : BackupRow {

    companion object {

        /** The only id this table's `CHECK` admits. */
        const val SINGLE_ROW_ID: Int = 1
    }
}

/** A row of `achievement`. */
@Serializable
data class AchievementRow(
    @SerialName("achievement_id") val achievementId: String,
    @SerialName("unlocked_at") val unlockedAt: Long,
) : BackupRow

/** A row of `quest_completion`, keyed by the quest and the period it was completed in. */
@Serializable
data class QuestCompletionRow(
    @SerialName("quest_id") val questId: String,
    @SerialName("period_start") val periodStart: Long,
    @SerialName("completed_at") val completedAt: Long,
) : BackupRow

/** A row of `collected_item`: one drop, not one collectible. */
@Serializable
data class CollectedItemRow(
    @SerialName("id") val id: Long,
    @SerialName("collectible_id") val collectibleId: String,
    @SerialName("source") val source: String,
    @SerialName("acquired_at") val acquiredAt: Long,
    @SerialName("session_id") val sessionId: Long? = null,
) : BackupRow

/** A row of `pet`: one hatched titan. */
@Serializable
data class PetRow(
    @SerialName("id") val id: Long,
    @SerialName("species_id") val speciesId: String,
    @SerialName("hatched_from_item_id") val hatchedFromItemId: Long,
    @SerialName("hatched_at") val hatchedAt: Long,
    @SerialName("xp") val xp: Long,
    @SerialName("strength") val strength: Int,
    @SerialName("endurance") val endurance: Int,
    @SerialName("mobility") val mobility: Int,
    @SerialName("nickname") val nickname: String?,
    @SerialName("is_active") val isActive: Boolean,
    @SerialName("released_at") val releasedAt: Long? = null,
    @SerialName("branch") val branch: String? = null,
    @SerialName("steadfast") val steadfast: Boolean = false,
    @SerialName("form_seen") val formSeen: String? = null,
) : BackupRow

/** A row of `pet_state`: where the simulation of a pet's life starts. */
@Serializable
data class PetStateRow(
    @SerialName("pet_id") val petId: Long,
    @SerialName("fuel") val fuel: Int,
    @SerialName("updated_at") val updatedAt: Long,
) : BackupRow

/** A row of `pet_feed`: one food drop eaten. [petId] is null when the pet that ate it is gone. */
@Serializable
data class PetFeedRow(
    @SerialName("collected_item_id") val collectedItemId: Long,
    @SerialName("pet_id") val petId: Long?,
    @SerialName("fed_at") val fedAt: Long,
) : BackupRow

/** A row of `food_seen`: the newest drop of a food the user has looked at. */
@Serializable
data class FoodSeenRow(
    @SerialName("collectible_id") val collectibleId: String,
    @SerialName("seen_up_to") val seenUpTo: Long,
) : BackupRow

/**
 * A row of `pet_unlock`: something unlocked for the titan. [origin] is the drop event that gave it, or null for one
 * earned before drops. [seenAt] is when the user first opened it in the inventory, or null while it is new.
 */
@Serializable
data class PetUnlockRow(
    @SerialName("key") val key: String,
    @SerialName("unlocked_at") val unlockedAt: Long,
    @SerialName("origin") val origin: String? = null,
    @SerialName("seen_at") val seenAt: Long? = null,
) : BackupRow

/** A row of `pet_backdrop`: the habitat drawn behind one pet, keyed by the pet. */
@Serializable
data class PetBackdropRow(
    @SerialName("pet_id") val petId: Long,
    @SerialName("habitat") val habitat: String,
) : BackupRow

/**
 * A row of `unlock_drop`: one level-up or achievement rolled for a titan drop, keyed by [event] (`level:<n>` or
 * `achievement:<id>`). [itemKey] is what it dropped, or null for nothing; [seen] is whether the drop's reveal has
 * played.
 */
@Serializable
data class UnlockDropRow(
    @SerialName("event") val event: String,
    @SerialName("item_key") val itemKey: String? = null,
    @SerialName("rolled_at") val rolledAt: Long,
    @SerialName("seen") val seen: Boolean = true,
) : BackupRow

/** A row of `pet_loadout`: one piece of gear worn by one pet, keyed by the pet and the slot. */
@Serializable
data class PetLoadoutRow(
    @SerialName("pet_id") val petId: Long,
    @SerialName("slot") val slot: String,
    @SerialName("gear") val gear: String,
) : BackupRow
