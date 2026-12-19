package com.titan.core.data.db

import com.titan.core.data.db.entity.AchievementEntity
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.FoodSeenEntity
import com.titan.core.data.db.entity.PetBackdropEntity
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.data.db.entity.PetLoadoutEntity
import com.titan.core.data.db.entity.PetStateEntity
import com.titan.core.data.db.entity.PetUnlockEntity
import com.titan.core.data.db.entity.QuestCompletionEntity
import com.titan.core.data.db.entity.SessionLootClaimEntity
import com.titan.core.data.db.entity.SessionPetClaimEntity
import com.titan.core.data.db.entity.SessionXpClaimEntity
import com.titan.core.data.db.entity.TemplateSetEntity
import com.titan.core.data.db.entity.UnlockDropEntity
import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.domain.backup.model.BackupTable

/** Seeds every one of the twenty tables through the backup DAO. */
suspend fun TitanDatabase.seedEveryTable() {
    val dao = backupDao()

    dao.insertMuscleGroups(
        listOf(
            muscleGroup(name = "CHEST").copy(id = 1, icon = "chest.webp"),
            muscleGroup(name = "TRICEPS").copy(id = 2),
        ),
    )
    dao.insertTags(
        listOf(
            tag(name = "PUSH", isSystem = true).copy(id = 1, color = "#ff0000"),
            tag(name = "favourites").copy(id = 2),
        ),
    )
    dao.insertExercises(
        listOf(
            exercise(name = "Bench Press").copy(
                id = 1,
                discipline = "POWERLIFTING",
                mechanicType = "COMPOUND",
                difficultyLevel = "INTERMEDIATE",
                defaultRest = 180,
                notes = "elbows in",
                instructions = "Lie on the bench…",
                icon = "bench.webp",
            ),
            exercise(name = "Sled Push", equipmentType = "OTHER").copy(id = 2, isCustom = true),
            exercise(name = "Rowing, Stationary", exerciseType = "ENDURANCE", equipmentType = "MACHINE").copy(
                id = 3,
                discipline = "CARDIO",
                workoutActivity = "ROWING",
            ),
        ),
    )
    dao.insertExerciseMuscleGroups(
        listOf(
            exerciseMuscleGroup(exerciseId = 1, muscleGroupId = 1, isPrimary = true),
            exerciseMuscleGroup(exerciseId = 1, muscleGroupId = 2, isPrimary = false),
        ),
    )
    dao.insertExerciseTags(listOf(ExerciseTagEntity(exerciseId = 1, tagId = 1)))

    seedTemplates()
    seedHistoryForBackup()
    seedProgressAndSpoils()
}

private suspend fun TitanDatabase.seedTemplates() {
    val dao = backupDao()
    dao.insertTemplates(listOf(template(name = "Push Day", category = "STRENGTH").copy(id = 1, icon = "push.webp")))
    dao.insertTemplateExercises(
        listOf(
            templateExercise(templateId = 1, exerciseId = 1, position = 0).copy(id = 1, notes = "Pause on the chest."),
        ),
    )
    dao.insertTemplateSets(
        listOf(
            TemplateSetEntity(id = 1, templateExerciseId = 1, setNumber = 1, reps = 5, weight = 60_000_000),
            TemplateSetEntity(id = 2, templateExerciseId = 1, setNumber = 2, setType = "DROP", reps = 8),
            TemplateSetEntity(id = 3, templateExerciseId = 1, setNumber = 3, duration = 45),
            TemplateSetEntity(id = 4, templateExerciseId = 1, setNumber = 4, duration = 1_800, distance = 500_000),
        ),
    )
}

/**
 * One finished session and one still running, the second unnamed and from no template — the three nullable columns
 * whose null is not the same as a blank, per docs/PERSISTENCE.md — and one imported from Health Connect.
 */
private suspend fun TitanDatabase.seedSessionsForBackup() {
    backupDao().insertSessions(
        listOf(
            session(
                templateId = 1,
                name = "Push Day",
                isInProgress = false,
                lastActiveAt = FINISHED_AT,
                createdAt = STARTED_AT,
                completedAt = FINISHED_AT,
            ).copy(
                id = 1,
                notes = "felt strong",
                calories = 610,
                caloriesSource = "ESTIMATE",
                rating = 5,
                updatedAt = FINISHED_AT,
                heartRateAvg = 138,
                heartRateMax = 171,
                importedFromFile = true,
            ),
            session(lastActiveAt = STARTED_AT, createdAt = STARTED_AT).copy(id = 2),
            session(
                name = "Morning run",
                isInProgress = false,
                lastActiveAt = FINISHED_AT,
                createdAt = STARTED_AT,
                completedAt = FINISHED_AT,
                healthConnectId = "3f1c-run",
                healthConnectActivity = "RUNNING",
            ).copy(id = 3),
        ),
    )
}

/**
 * The sessions of [seedSessionsForBackup] and, under the finished one, two exercises, a set performed and one only
 * planned, and the record the performed set holds.
 */
private suspend fun TitanDatabase.seedHistoryForBackup() {
    seedSessionsForBackup()
    val dao = backupDao()
    dao.insertSessionExercises(
        listOf(
            sessionExercise(sessionId = 1, exerciseId = 1, position = 0, templateExerciseId = 1, supersetGroup = 0)
                .copy(id = 1, notes = "paused reps", createdAt = STARTED_AT, updatedAt = FINISHED_AT),
            sessionExercise(sessionId = 1, exerciseId = 2, position = 1, supersetGroup = 1)
                .copy(id = 2, createdAt = STARTED_AT, updatedAt = FINISHED_AT),
        ),
    )
    dao.insertSets(
        listOf(
            workoutSet(sessionExerciseId = 1, setNumber = 1, completedAt = FINISHED_AT, reps = 5, weight = 100_000_000)
                .copy(id = 1, rpe = 85, restAfter = 180, createdAt = STARTED_AT, updatedAt = FINISHED_AT),
            workoutSet(sessionExerciseId = 2, setNumber = 1, isCompleted = false, completedAt = 0)
                .copy(
                    id = 2,
                    duration = 60,
                    distance = 2_000,
                    heartRateAvg = 150,
                    heartRateMax = 172,
                    elevationGain = 4_500,
                    steps = 2_600,
                ),
        ),
    )
    dao.insertPersonalRecords(
        listOf(
            personalRecord(exerciseId = 1, workoutSetId = 1, achievedAt = FINISHED_AT)
                .copy(id = 1, weight = 100_000_000, reps = 5, estimated1Rm = 116_666_666),
        ),
    )
}

/** Every site a tape goes round. */
private fun everySiteMeasured() =
    bodyMeasurement(
        neck = 390,
        shoulders = 1_210,
        chest = 1_050,
        waist = 830,
        hips = 980,
        arm = 380,
        forearm = 300,
        thigh = 600,
        calf = 390,
        bodyFat = 152,
        notes = "morning",
    )

private suspend fun TitanDatabase.seedProgressAndSpoils() {
    val dao = backupDao()
    dao.insertBodyMeasurements(
        listOf(
            everySiteMeasured().copy(id = 1, createdAt = STARTED_AT, updatedAt = STARTED_AT),
            bodyMeasurement(weight = null, waist = 828).copy(id = 2, createdAt = STARTED_AT, updatedAt = STARTED_AT),
            bodyMeasurement(bodyFat = 180)
                .copy(id = 3, createdAt = FINISHED_AT, updatedAt = FINISHED_AT, fromHealthConnect = true),
        ),
    )
    dao.insertDeletedHealthConnectSessions(listOf(DeletedHealthConnectSessionEntity("3f1c-deleted-run", STARTED_AT)))
    dao.insertXpClaims(listOf(SessionXpClaimEntity(sessionId = 1)))
    dao.insertLootClaims(listOf(SessionLootClaimEntity(sessionId = 1)))
    dao.insertPetClaims(listOf(SessionPetClaimEntity(sessionId = 1)))
    dao.insertUserProgress(
        listOf(
            UserProgressEntity(
                totalXp = 4_200,
                currentLevel = 8,
                currentStreak = 3,
                longestStreak = 11,
                lastCountedAt = FINISHED_AT,
                protectionRemaining = 0,
                protectionPeriod = "2026-09",
                protectionConsumedAt = STARTED_AT,
            ),
        ),
    )
    dao.insertAchievements(
        listOf(
            AchievementEntity(achievementId = "first_workout", unlockedAt = FINISHED_AT),
            AchievementEntity(achievementId = "from_a_newer_version", unlockedAt = FINISHED_AT),
        ),
    )
    dao.insertQuestCompletions(
        listOf(QuestCompletionEntity(questId = "weekly_volume", periodStart = STARTED_AT, completedAt = FINISHED_AT)),
    )
    seedPets()
}

private suspend fun TitanDatabase.seedPets() {
    backupDao().insertCollectedItems(
        listOf(
            CollectedItemEntity(
                id = 1,
                collectibleId = "steel_shaker",
                source = "session_finished",
                acquiredAt = FINISHED_AT,
                sessionId = 1,
            ),
            CollectedItemEntity(
                id = 2,
                collectibleId = "steel_shaker",
                source = "session_finished",
                acquiredAt = FINISHED_AT,
            ),
            CollectedItemEntity(
                id = 3,
                collectibleId = "pet_egg",
                source = "session_finished",
                acquiredAt = FINISHED_AT,
            ),
            CollectedItemEntity(
                id = 4,
                collectibleId = "pet_egg",
                source = "session_finished",
                acquiredAt = FINISHED_AT,
            ),
            CollectedItemEntity(
                id = 5,
                collectibleId = "steak",
                source = "session_finished",
                acquiredAt = FINISHED_AT,
                sessionId = 1,
            ),
        ),
    )
    backupDao().insertPets(
        listOf(
            PetEntity(
                id = 1,
                speciesId = "iron_cub",
                hatchedFromItemId = 3,
                hatchedAt = FINISHED_AT,
                xp = 240,
                strength = 12,
                endurance = 3,
                mobility = 1,
                nickname = "Brick",
                isActive = true,
            ),
            PetEntity(id = 2, speciesId = "from_a_newer_version", hatchedFromItemId = 4, hatchedAt = FINISHED_AT),
        ),
    )
    seedTitanState()
}

private suspend fun TitanDatabase.seedTitanState() {
    backupDao().insertPetStates(
        listOf(
            PetStateEntity(1, fuel = 22, updatedAt = FINISHED_AT),
            PetStateEntity(2, fuel = 64, updatedAt = FINISHED_AT),
        ),
    )
    backupDao().insertPetFeeds(listOf(PetFeedEntity(collectedItemId = 5, petId = 1, fedAt = FINISHED_AT)))
    backupDao().insertPetLoadouts(
        listOf(
            PetLoadoutEntity(1, "eyes", "shades"),
            PetLoadoutEntity(1, "head", "headband"),
            PetLoadoutEntity(2, "tail", "a_newer_gear"),
        ),
    )
    backupDao().insertPetBackdrops(listOf(PetBackdropEntity(1, "sauna"), PetBackdropEntity(2, "a_newer_habitat")))
    backupDao().insertUnlockDrops(
        listOf(
            UnlockDropEntity("achievement:first_workout", itemKey = null, rolledAt = FINISHED_AT, seen = true),
            UnlockDropEntity("level:2", itemKey = "sauna", rolledAt = FINISHED_AT, seen = true),
            UnlockDropEntity("level:3", itemKey = "from_a_newer_version", rolledAt = FINISHED_AT, seen = false),
        ),
    )
    backupDao().insertFoodSeen(listOf(FoodSeenEntity(collectibleId = "steak", seenUpTo = 5)))
    backupDao().insertPetUnlocks(
        listOf(PetUnlockEntity("from_a_newer_version", FINISHED_AT), PetUnlockEntity("sauna", FINISHED_AT)),
    )
}

/** Every row of [table], as raw column-to-value maps, for an assertion that names no entity type. */
fun TitanDatabase.dumpTable(table: BackupTable): List<Map<String, String?>> =
    query("SELECT * FROM `${table.tableName}`", emptyArray()).use { cursor ->
        buildList {
            while (cursor.moveToNext()) {
                add(
                    (0 until cursor.columnCount).associate { column ->
                        cursor.getColumnName(column) to if (cursor.isNull(column)) null else cursor.getString(column)
                    },
                )
            }
        }
    }

/** The whole database as raw rows, table by table — what "byte-identical to before" is asserted against. */
fun TitanDatabase.dumpEverything(): Map<BackupTable, List<Map<String, String?>>> =
    BackupTable.entries.associateWith { dumpTable(it) }

const val STARTED_AT: Long = 1_788_600_000_000L
const val FINISHED_AT: Long = 1_788_603_600_000L
