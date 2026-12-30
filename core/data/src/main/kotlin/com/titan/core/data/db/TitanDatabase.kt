package com.titan.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.titan.core.data.db.dao.AchievementDao
import com.titan.core.data.db.dao.BackupDao
import com.titan.core.data.db.dao.BodyMeasurementDao
import com.titan.core.data.db.dao.CollectedItemDao
import com.titan.core.data.db.dao.DeletedHealthConnectSessionDao
import com.titan.core.data.db.dao.ExerciseDao
import com.titan.core.data.db.dao.LoadoutDao
import com.titan.core.data.db.dao.LocalDataDao
import com.titan.core.data.db.dao.MuscleGroupDao
import com.titan.core.data.db.dao.PantryDao
import com.titan.core.data.db.dao.PersonalRecordDao
import com.titan.core.data.db.dao.PetDao
import com.titan.core.data.db.dao.PetStateDao
import com.titan.core.data.db.dao.PetUnlockDao
import com.titan.core.data.db.dao.ProgressPhotoDao
import com.titan.core.data.db.dao.QuestCompletionDao
import com.titan.core.data.db.dao.SessionDeletionDao
import com.titan.core.data.db.dao.SessionExerciseDao
import com.titan.core.data.db.dao.SessionLootClaimDao
import com.titan.core.data.db.dao.SessionPetClaimDao
import com.titan.core.data.db.dao.SessionXpClaimDao
import com.titan.core.data.db.dao.TagDao
import com.titan.core.data.db.dao.UserProgressDao
import com.titan.core.data.db.dao.WorkoutSessionDao
import com.titan.core.data.db.dao.WorkoutSetDao
import com.titan.core.data.db.dao.WorkoutTemplateDao
import com.titan.core.data.db.entity.AchievementEntity
import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.DeletedHealthConnectSessionEntity
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.db.entity.ExerciseSpanEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.FoodSeenEntity
import com.titan.core.data.db.entity.HealthConnectBodyImportEntity
import com.titan.core.data.db.entity.MuscleGroupEntity
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.entity.PetBackdropEntity
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.data.db.entity.PetLoadoutEntity
import com.titan.core.data.db.entity.PetStateEntity
import com.titan.core.data.db.entity.PetUnlockEntity
import com.titan.core.data.db.entity.ProgressPhotoEntity
import com.titan.core.data.db.entity.QuestCompletionEntity
import com.titan.core.data.db.entity.SessionExerciseEntity
import com.titan.core.data.db.entity.SessionLootClaimEntity
import com.titan.core.data.db.entity.SessionPetClaimEntity
import com.titan.core.data.db.entity.SessionXpClaimEntity
import com.titan.core.data.db.entity.TagEntity
import com.titan.core.data.db.entity.TemplateExerciseEntity
import com.titan.core.data.db.entity.TemplateSetEntity
import com.titan.core.data.db.entity.TrainingWeekEntity
import com.titan.core.data.db.entity.UnlockDropEntity
import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.entity.WorkoutSetEntity
import com.titan.core.data.db.entity.WorkoutTemplateEntity
import com.titan.core.domain.backup.VersionOneSeedActivities
import com.titan.core.domain.gamification.Drops
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.PetStage
import com.titan.core.domain.time.Clock

@Database(
    entities = [
        ExerciseEntity::class,
        MuscleGroupEntity::class,
        ExerciseMuscleGroupEntity::class,
        TagEntity::class,
        ExerciseTagEntity::class,
        WorkoutTemplateEntity::class,
        TemplateExerciseEntity::class,
        TemplateSetEntity::class,
        WorkoutSessionEntity::class,
        SessionExerciseEntity::class,
        WorkoutSetEntity::class,
        PersonalRecordEntity::class,
        BodyMeasurementEntity::class,
        UserProgressEntity::class,
        AchievementEntity::class,
        SessionXpClaimEntity::class,
        SessionLootClaimEntity::class,
        QuestCompletionEntity::class,
        CollectedItemEntity::class,
        ProgressPhotoEntity::class,
        PetEntity::class,
        PetStateEntity::class,
        PetLoadoutEntity::class,
        PetBackdropEntity::class,
        PetFeedEntity::class,
        FoodSeenEntity::class,
        PetUnlockEntity::class,
        UnlockDropEntity::class,
        SessionPetClaimEntity::class,
        HealthConnectBodyImportEntity::class,
        DeletedHealthConnectSessionEntity::class,
        TrainingWeekEntity::class,
        ExerciseSpanEntity::class,
    ],
    version = 6,
    exportSchema = true,
)
@Suppress("TooManyFunctions")
abstract class TitanDatabase : RoomDatabase() {

    abstract fun exerciseDao(): ExerciseDao
    abstract fun localDataDao(): LocalDataDao
    abstract fun muscleGroupDao(): MuscleGroupDao
    abstract fun tagDao(): TagDao
    abstract fun workoutTemplateDao(): WorkoutTemplateDao
    abstract fun workoutSessionDao(): WorkoutSessionDao
    abstract fun deletedHealthConnectSessionDao(): DeletedHealthConnectSessionDao
    abstract fun sessionDeletionDao(): SessionDeletionDao
    abstract fun sessionExerciseDao(): SessionExerciseDao
    abstract fun workoutSetDao(): WorkoutSetDao
    abstract fun personalRecordDao(): PersonalRecordDao
    abstract fun bodyMeasurementDao(): BodyMeasurementDao
    abstract fun userProgressDao(): UserProgressDao
    abstract fun achievementDao(): AchievementDao
    abstract fun sessionXpClaimDao(): SessionXpClaimDao
    abstract fun sessionLootClaimDao(): SessionLootClaimDao
    abstract fun questCompletionDao(): QuestCompletionDao
    abstract fun collectedItemDao(): CollectedItemDao
    abstract fun progressPhotoDao(): ProgressPhotoDao
    abstract fun petDao(): PetDao
    abstract fun petStateDao(): PetStateDao
    abstract fun pantryDao(): PantryDao
    abstract fun petUnlockDao(): PetUnlockDao
    abstract fun loadoutDao(): LoadoutDao
    abstract fun sessionPetClaimDao(): SessionPetClaimDao

    abstract fun backupDao(): BackupDao

    companion object {
        val foreignKeysCallback = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }

        /**
         * Re-creates `user_progress` with the `CHECK` that pins it to one row. Anything that opens the database must
         * add this callback, tests included.
         */
        val singleRowProgressCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `user_progress`")
                db.execSQL(UserProgressEntity.CREATE_TABLE_SQL)
            }
        }

        /**
         * Installs [TrainingRollup]'s triggers. Anything that opens the database must add this callback, tests
         * included.
         */
        val trainingRollupCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) = TrainingRollup.install(db)
        }

        /** Seeds the bundled exercise catalogue and the default templates on a fresh install. */
        fun seedCallback(context: Context) =
            object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    DatabaseSeed.insertInto(db, context)
                }
            }

        /**
         * Version 2: the Titans milestone's tables and the Health Connect sync's columns. Additive. Also spends the pet
         * claim of every finished session, marks missing calories as cleared, sets the activity of seeded cardio
         * exercises, and runs [PetUnlockBackfill].
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2_STATEMENTS.forEach(db::execSQL)
                PetUnlockBackfill.run(db, now = Clock.SYSTEM.nowMillis())
            }
        }

        /** What [MIGRATION_1_2] runs, in order. */
        private val MIGRATION_1_2_STATEMENTS: List<String> = listOf(
            """
                        CREATE TABLE IF NOT EXISTS `pet` (
                            `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                            `species_id` TEXT NOT NULL,
                            `hatched_from_item_id` INTEGER NOT NULL,
                            `hatched_at` INTEGER NOT NULL,
                            `xp` INTEGER NOT NULL,
                            `strength` INTEGER NOT NULL,
                            `endurance` INTEGER NOT NULL,
                            `mobility` INTEGER NOT NULL,
                            `nickname` TEXT,
                            `is_active` INTEGER NOT NULL,
                            `released_at` INTEGER,
                            FOREIGN KEY(`hatched_from_item_id`) REFERENCES `collected_item`(`id`)
                                ON UPDATE NO ACTION ON DELETE RESTRICT
                        )
            """.trimIndent(),
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_pet_hatched_from_item_id` " +
                "ON `pet` (`hatched_from_item_id`)",
            "ALTER TABLE `collected_item` ADD COLUMN `session_id` INTEGER " +
                "REFERENCES `workout_session`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL",
            "CREATE INDEX IF NOT EXISTS `index_collected_item_session_id` ON `collected_item` (`session_id`)",
            "CREATE INDEX IF NOT EXISTS `index_collected_item_collectible_id_acquired_at` " +
                "ON `collected_item` (`collectible_id`, `acquired_at`)",
            "ALTER TABLE `workout_session` ADD COLUMN `health_connect_id` TEXT",
            "ALTER TABLE `workout_session` ADD COLUMN `health_connect_activity` TEXT",
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_workout_session_health_connect_id` " +
                "ON `workout_session` (`health_connect_id`)",
            "ALTER TABLE `workout_session` ADD COLUMN `calories_source` TEXT",
            "ALTER TABLE `workout_session` ADD COLUMN `heart_rate_avg` INTEGER",
            "ALTER TABLE `workout_session` ADD COLUMN `heart_rate_max` INTEGER",
            "ALTER TABLE `workout_session` ADD COLUMN `imported_from_file` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `body_measurement` ADD COLUMN `from_health_connect` INTEGER NOT NULL DEFAULT 0",
            "ALTER TABLE `exercise` ADD COLUMN `workout_activity` TEXT",
            """
                        CREATE TABLE IF NOT EXISTS `pet_state` (
                            `pet_id` INTEGER NOT NULL,
                            `fuel` INTEGER NOT NULL,
                            `energy` INTEGER NOT NULL,
                            `spirit` INTEGER NOT NULL,
                            `activity` TEXT NOT NULL,
                            `activity_started_at` INTEGER NOT NULL,
                            `activity_ends_at` INTEGER,
                            `resume_activity` TEXT,
                            `updated_at` INTEGER NOT NULL,
                            PRIMARY KEY(`pet_id`),
                            FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
            """.trimIndent(),
            """
                        CREATE TABLE IF NOT EXISTS `pet_feed` (
                            `collected_item_id` INTEGER NOT NULL,
                            `pet_id` INTEGER,
                            `fed_at` INTEGER NOT NULL,
                            PRIMARY KEY(`collected_item_id`),
                            FOREIGN KEY(`collected_item_id`) REFERENCES `collected_item`(`id`)
                                ON UPDATE NO ACTION ON DELETE RESTRICT,
                            FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) ON UPDATE NO ACTION ON DELETE SET NULL
                        )
            """.trimIndent(),
            "CREATE INDEX IF NOT EXISTS `index_pet_feed_pet_id` ON `pet_feed` (`pet_id`)",
            "CREATE TABLE IF NOT EXISTS `food_seen` " +
                "(`collectible_id` TEXT NOT NULL, `seen_up_to` INTEGER NOT NULL, PRIMARY KEY(`collectible_id`))",
            """
                        CREATE TABLE IF NOT EXISTS `session_pet_claim` (
                            `session_id` INTEGER NOT NULL,
                            PRIMARY KEY(`session_id`),
                            FOREIGN KEY(`session_id`) REFERENCES `workout_session`(`id`)
                                ON UPDATE NO ACTION ON DELETE CASCADE
                        )
            """.trimIndent(),
            "CREATE TABLE IF NOT EXISTS `pet_unlock` " +
                "(`key` TEXT NOT NULL, `unlocked_at` INTEGER NOT NULL, PRIMARY KEY(`key`))",
            "CREATE TABLE IF NOT EXISTS `health_connect_body_import` " +
                "(`record_id` TEXT NOT NULL, `measured_at` INTEGER NOT NULL, `metric` TEXT NOT NULL, " +
                "PRIMARY KEY(`record_id`))",
            "CREATE TABLE IF NOT EXISTS `deleted_health_connect_session` (`health_connect_id` TEXT NOT NULL, " +
                "`started_at` INTEGER NOT NULL, PRIMARY KEY(`health_connect_id`))",
            "CREATE TABLE IF NOT EXISTS `pet_loadout` (`pet_id` INTEGER NOT NULL, `slot` TEXT NOT NULL, " +
                "`gear` TEXT NOT NULL, PRIMARY KEY(`pet_id`, `slot`), FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "INSERT INTO `session_pet_claim` (`session_id`) " +
                "SELECT `id` FROM `workout_session` WHERE `is_in_progress` = 0",
            "UPDATE `workout_session` SET `calories_source` = 'USER' " +
                "WHERE `is_in_progress` = 0 AND `calories` IS NULL",
        ) + VersionOneSeedActivities.ENTRIES.map { entry ->
            "UPDATE `exercise` SET `workout_activity` = '${entry.activity.name}' " +
                "WHERE `is_custom` = 0 AND `machine_brand` IS NULL " +
                "AND `name` = '${entry.name.replace("'", "''")}' AND `equipment_type` = '${entry.equipmentType.name}'"
        }

        /**
         * Version 3: the titan's life became a simulation, and gear and habitats drop at random. Rebuilds `pet_state`
         * around `fuel`, moves the `home` slot to `pet_backdrop` and the other slots onto the body, and claims every
         * level and achievement already reached. `updated_at` moves on by 1 ms.
         */
        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_2_3_STATEMENTS.forEach(db::execSQL)
            }
        }

        private val MIGRATION_2_3_STATEMENTS: List<String> = listOf(
            """
                        CREATE TABLE IF NOT EXISTS `pet_state_v3` (
                            `pet_id` INTEGER NOT NULL,
                            `fuel` INTEGER NOT NULL,
                            `updated_at` INTEGER NOT NULL,
                            PRIMARY KEY(`pet_id`),
                            FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE
                        )
            """.trimIndent(),
            "INSERT INTO `pet_state_v3` (`pet_id`, `fuel`, `updated_at`) " +
                "SELECT `pet_id`, MIN(MAX(`fuel`, 0), 100), " +
                "CASE WHEN `updated_at` = 9223372036854775807 THEN `updated_at` ELSE `updated_at` + 1 END " +
                "FROM `pet_state`",
            "DROP TABLE `pet_state`",
            "ALTER TABLE `pet_state_v3` RENAME TO `pet_state`",
            "CREATE TABLE IF NOT EXISTS `pet_backdrop` (`pet_id` INTEGER NOT NULL, `habitat` TEXT NOT NULL, " +
                "PRIMARY KEY(`pet_id`), FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "INSERT INTO `pet_backdrop` (`pet_id`, `habitat`) SELECT `pet_id`, `gear` FROM `pet_loadout` WHERE `slot` = 'home'",
            "DELETE FROM `pet_loadout` WHERE `slot` = 'home'",
            "UPDATE OR IGNORE `pet_loadout` SET `slot` = 'eyes' WHERE `slot` = 'face'",
            "DELETE FROM `pet_loadout` WHERE `slot` = 'face'",
            "UPDATE OR IGNORE `pet_loadout` SET `slot` = 'neck' WHERE `slot` = 'chest'",
            "DELETE FROM `pet_loadout` WHERE `slot` = 'chest'",
            "ALTER TABLE `pet_unlock` ADD COLUMN `origin` TEXT",
            "ALTER TABLE `pet_unlock` ADD COLUMN `seen_at` INTEGER",
            "UPDATE `pet_unlock` SET `seen_at` = `unlocked_at`",
            "CREATE TABLE IF NOT EXISTS `unlock_drop` (`event` TEXT NOT NULL, `item_key` TEXT, " +
                "`rolled_at` INTEGER NOT NULL, `seen` INTEGER NOT NULL, PRIMARY KEY(`event`))",
            "WITH RECURSIVE `level`(`n`) AS (" +
                "SELECT 2 WHERE (SELECT MAX(`current_level`) FROM `user_progress`) >= 2 " +
                "UNION ALL SELECT `n` + 1 FROM `level` WHERE `n` < ${Drops.LAST_DROP_LEVEL} " +
                "AND `n` < (SELECT MAX(`current_level`) FROM `user_progress`)) " +
                "INSERT OR IGNORE INTO `unlock_drop` (`event`, `item_key`, `rolled_at`, `seen`) " +
                "SELECT 'level:' || `n`, NULL, $NOW_MILLIS, 1 FROM `level`",
            "INSERT OR IGNORE INTO `unlock_drop` (`event`, `item_key`, `rolled_at`, `seen`) " +
                "SELECT 'achievement:' || `achievement_id`, NULL, $NOW_MILLIS, 1 FROM `achievement`",
        )

        /** SQLite's clock, in epoch milliseconds: when a migration stamps the claims it seeds. */
        private const val NOW_MILLIS = "CAST(strftime('%s', 'now') AS INTEGER) * 1000"

        /**
         * Version 4: a pet's evolution (`branch`, `steadfast`, `form_seen`). Additive. `SettlePetEvolutionUseCase`
         * decides the branches at the next launch.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pet` ADD COLUMN `branch` TEXT")
                db.execSQL("ALTER TABLE `pet` ADD COLUMN `steadfast` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet` ADD COLUMN `form_seen` TEXT")
                db.execSQL(
                    "UPDATE `pet` SET `form_seen` = `species_id` || '.juvenile' WHERE `xp` >= ?",
                    arrayOf<Any>(XpCalculator.xpRequiredForLevel(PetStage.JUVENILE.fromLevel)),
                )
            }
        }

        /** Version 5: the training rollup, computed from the history, and the index it is recomputed through. */
        val MIGRATION_4_5: Migration = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_session_completed_at` " +
                        "ON `workout_session` (`completed_at`)",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `training_week` (`week` INTEGER NOT NULL, `volume` INTEGER, " +
                        "`training_days` INTEGER NOT NULL, `session_count` INTEGER NOT NULL, " +
                        "`training_millis` INTEGER NOT NULL, PRIMARY KEY(`week`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `exercise_span` (`span` INTEGER NOT NULL, " +
                        "`exercise_id` INTEGER NOT NULL, `set_count` INTEGER NOT NULL, " +
                        "`working_set_count` INTEGER NOT NULL, `volume` INTEGER NOT NULL, " +
                        "`halved_volume` INTEGER NOT NULL, `last_finished_at` INTEGER, " +
                        "PRIMARY KEY(`span`, `exercise_id`))",
                )
                TrainingRollup.rebuild(db)
                TrainingRollup.install(db)
            }
        }

        /** Version 6: indexes that find the latest record of a kind and session of a template, and count what finished. */
        val MIGRATION_5_6: Migration = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP INDEX IF EXISTS `index_personal_record_exercise_id_achieved_at`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_personal_record_exercise_id_pr_type_achieved_at` " +
                        "ON `personal_record` (`exercise_id`, `pr_type`, `achieved_at`)",
                )
                db.execSQL("DROP INDEX IF EXISTS `index_workout_session_completed_at`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS " +
                        "`index_workout_session_completed_at_is_in_progress_health_connect_id` " +
                        "ON `workout_session` (`completed_at`, `is_in_progress`, `health_connect_id`)",
                )
                db.execSQL("DROP INDEX IF EXISTS `index_workout_session_template_id`")
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_workout_session_template_id_created_at` " +
                        "ON `workout_session` (`template_id`, `created_at`)",
                )
            }
        }

        /** Every migration. There is no destructive fallback. */
        val MIGRATIONS: Array<Migration> = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_5,
            MIGRATION_5_6,
        )
    }
}
