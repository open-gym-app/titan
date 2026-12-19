package com.titan.core.domain.backup.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A whole device's data as one versioned JSON document: every table in the schema and the user's settings. [exportedAt]
 * is epoch milliseconds UTC. See docs/export-schema.md for the version history.
 */
@Serializable
data class ExportDocument(
    @SerialName("schema_version") val schemaVersion: Int = SCHEMA_VERSION,
    @SerialName("exported_at") val exportedAt: Long,
    @SerialName("app_version") val appVersion: String,
    @SerialName("preferences") val preferences: PreferencesPayload,
    @SerialName("muscle_group") val muscleGroup: List<MuscleGroupRow> = emptyList(),
    @SerialName("tag") val tag: List<TagRow> = emptyList(),
    @SerialName("exercise") val exercise: List<ExerciseRow> = emptyList(),
    @SerialName("exercise_muscle_group") val exerciseMuscleGroup: List<ExerciseMuscleGroupRow> = emptyList(),
    @SerialName("exercise_tag") val exerciseTag: List<ExerciseTagRow> = emptyList(),
    @SerialName("workout_template") val workoutTemplate: List<WorkoutTemplateRow> = emptyList(),
    @SerialName("template_exercise") val templateExercise: List<TemplateExerciseRow> = emptyList(),
    @SerialName("template_set") val templateSet: List<TemplateSetRow> = emptyList(),
    @SerialName("workout_session") val workoutSession: List<WorkoutSessionRow> = emptyList(),
    @SerialName("session_exercise") val sessionExercise: List<SessionExerciseRow> = emptyList(),
    @SerialName("workout_set") val workoutSet: List<WorkoutSetRow> = emptyList(),
    @SerialName("personal_record") val personalRecord: List<PersonalRecordRow> = emptyList(),
    @SerialName("body_measurement") val bodyMeasurement: List<BodyMeasurementRow> = emptyList(),
    @SerialName("deleted_health_connect_session")
    val deletedHealthConnectSession: List<DeletedHealthConnectSessionRow> = emptyList(),
    @SerialName("session_xp_claim") val sessionXpClaim: List<SessionXpClaimRow> = emptyList(),
    @SerialName("session_loot_claim") val sessionLootClaim: List<SessionLootClaimRow> = emptyList(),
    @SerialName("session_pet_claim") val sessionPetClaim: List<SessionPetClaimRow> = emptyList(),
    @SerialName("user_progress") val userProgress: List<UserProgressRow> = emptyList(),
    @SerialName("achievement") val achievement: List<AchievementRow> = emptyList(),
    @SerialName("quest_completion") val questCompletion: List<QuestCompletionRow> = emptyList(),
    @SerialName("collected_item") val collectedItem: List<CollectedItemRow> = emptyList(),
    @SerialName("pet") val pet: List<PetRow> = emptyList(),
    @SerialName("pet_state") val petState: List<PetStateRow> = emptyList(),
    @SerialName("pet_loadout") val petLoadout: List<PetLoadoutRow> = emptyList(),
    @SerialName("pet_backdrop") val petBackdrop: List<PetBackdropRow> = emptyList(),
    @SerialName("pet_feed") val petFeed: List<PetFeedRow> = emptyList(),
    @SerialName("food_seen") val foodSeen: List<FoodSeenRow> = emptyList(),
    @SerialName("pet_unlock") val petUnlock: List<PetUnlockRow> = emptyList(),
    @SerialName("unlock_drop") val unlockDrop: List<UnlockDropRow> = emptyList(),
) {

    /** The rows this document holds for [table]. */
    fun rows(table: BackupTable): List<BackupRow> =
        when (table) {
            BackupTable.MUSCLE_GROUP -> muscleGroup
            BackupTable.TAG -> tag
            BackupTable.EXERCISE -> exercise
            BackupTable.EXERCISE_MUSCLE_GROUP -> exerciseMuscleGroup
            BackupTable.EXERCISE_TAG -> exerciseTag
            BackupTable.WORKOUT_TEMPLATE -> workoutTemplate
            BackupTable.TEMPLATE_EXERCISE -> templateExercise
            BackupTable.TEMPLATE_SET -> templateSet
            BackupTable.WORKOUT_SESSION -> workoutSession
            BackupTable.SESSION_EXERCISE -> sessionExercise
            BackupTable.WORKOUT_SET -> workoutSet
            BackupTable.PERSONAL_RECORD -> personalRecord
            BackupTable.BODY_MEASUREMENT -> bodyMeasurement
            BackupTable.DELETED_HEALTH_CONNECT_SESSION -> deletedHealthConnectSession
            BackupTable.SESSION_XP_CLAIM -> sessionXpClaim
            BackupTable.SESSION_LOOT_CLAIM -> sessionLootClaim
            BackupTable.SESSION_PET_CLAIM -> sessionPetClaim
            BackupTable.USER_PROGRESS -> userProgress
            BackupTable.ACHIEVEMENT -> achievement
            BackupTable.QUEST_COMPLETION -> questCompletion
            BackupTable.COLLECTED_ITEM -> collectedItem
            BackupTable.PET -> pet
            BackupTable.PET_STATE -> petState
            BackupTable.PET_LOADOUT -> petLoadout
            BackupTable.PET_BACKDROP -> petBackdrop
            BackupTable.PET_FEED -> petFeed
            BackupTable.FOOD_SEEN -> foodSeen
            BackupTable.PET_UNLOCK -> petUnlock
            BackupTable.UNLOCK_DROP -> unlockDrop
        }

    /** How many rows the whole document holds, across every table. */
    val rowCount: Long get() = BackupTable.entries.sumOf { rows(it).size.toLong() }

    companion object {

        /** The version stamped into every document written, and the newest a reader accepts. */
        const val SCHEMA_VERSION: Int = 4
    }
}
