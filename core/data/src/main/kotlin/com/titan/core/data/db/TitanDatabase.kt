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
    ],
    version = 4,
    exportSchema = true,
)
// One abstract getter per DAO is what a Room database is, so the count grows with the schema.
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

    /**
     * Every table, whole, for export and import — see [BackupDao] for why backup gets a DAO of
     * its own rather than reaching through the ones the screens use.
     */
    abstract fun backupDao(): BackupDao

    companion object {
        val foreignKeysCallback = object : Callback() {
            override fun onOpen(db: SupportSQLiteDatabase) {
                db.execSQL("PRAGMA foreign_keys = ON")
            }
        }

        /**
         * Re-creates `user_progress` with the `CHECK` that pins it to one row.
         *
         * Room has no way to express a `CHECK` in `@Entity` (2.8), so the table it generates
         * accepts any id and the single-row rule would live in the callers instead — which is
         * exactly what [UserProgressEntity] refuses to rely on. This drops the table Room has
         * just created and puts back the same one with the constraint on it, from
         * [UserProgressEntity.CREATE_TABLE_SQL].
         *
         * Safe because it runs in `onCreate`, moments after `createAllTables` and before
         * anything can have written a row: there is never data to lose. Room's own schema
         * validation compares columns, indices and foreign keys and does not look at check
         * constraints, so the rebuilt table still validates as the one the entities describe —
         * which also means a column added to [UserProgressEntity] and not to the statement
         * fails that validation rather than passing silently.
         *
         * Anything that opens the database must add this callback, tests included, or the
         * constraint is simply absent there.
         */
        val singleRowProgressCallback = object : Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("DROP TABLE IF EXISTS `user_progress`")
                db.execSQL(UserProgressEntity.CREATE_TABLE_SQL)
            }
        }

        /**
         * Seeds the bundled exercise catalogue and the default templates on a fresh install.
         * Takes a `Context` because the seed needs two things from the platform: the generated
         * SQL asset, and the string resources the default templates are named from.
         */
        fun seedCallback(context: Context) =
            object : Callback() {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    DatabaseSeed.insertInto(db, context)
                }
            }

        /**
         * Version 2: the Titans milestone's tables and the Health Connect sync's columns, added
         * once for both.
         *
         * Additive only — new tables, plus a nullable `session_id` column and two indexes on
         * `collected_item`, the two nullable Health Connect columns, their unique index, a
         * nullable `calories_source`, the two nullable heart rate columns and an `imported_from_file`
         * flag that defaults to 0 on `workout_session`, a `from_health_connect` flag on
         * `body_measurement` that defaults to 0, and a nullable
         * `workout_activity` on `exercise` — so every row a version 1 install holds is where it was
         * afterwards, a drop from before the upgrade reading back with no session, a session with
         * no Health Connect record, calories of unknown origin (or, with none, cleared), no heart
         * rate and logged here rather than imported from a file, and a measurement logged by hand.
         * The statements are the ones Room generates for the entities (`schemas/2.json`), which
         * `DatabaseMigrationTest` holds this to.
         *
         * The statements write one kind of row: a `session_pet_claim` for every session already finished.
         * Those sessions were finished before any pet existed, so their claim is spent the way
         * `GrowPetUseCase` spends one with no pet to pay: without it, a later re-entry of their
         * cascade (a history import replaying them, a recovery pass) would bill the first pet
         * hatched for the whole of the history before it.
         *
         * And they fill two columns. A finished session with no calories gets the `USER` source of
         * calories the user cleared: version 1 cleared a figure without a trace, so an empty one
         * may be the user's word that the workout was not measured, and only that marker keeps a
         * figure read from Health Connect out of it (`WorkoutSession.acceptsMeasuredCalories`). A
         * session that only had nothing to estimate from loses no more than that read. And the
         * seeded cardio exercises Health Connect has a type for get their `workout_activity`. The
         * seed runs on a fresh install only, so a version 1 install's catalogue would otherwise
         * write every treadmill run to Health Connect as "other workout" for good. See
         * [VersionOneSeedActivities] for why matching those rows by name is safe.
         *
         * Then it stores what the install's training has already unlocked for the titan, stamped
         * with the moment of the upgrade — see [PetUnlockBackfill].
         */
        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_1_2_STATEMENTS.forEach(db::execSQL)
                PetUnlockBackfill.run(db, now = Clock.SYSTEM.nowMillis())
            }
        }

        /**
         * What [MIGRATION_1_2] runs, in order. Four changes to version 1 tables, all additive:
         * `collected_item` gains a nullable column, so every drop already held reads back with no
         * session, and two indexes; `workout_session` gains the two nullable columns of a session
         * imported from Health Connect, and a unique index over the record id, which every row
         * already held passes with its NULL, the nullable source of its calories, unknown on
         * every row already held but a finished one without a figure — version 1 never recorded
         * whether a figure was an estimate — and the nullable average and highest heart rate read
         * from Health Connect, none on every row already held, and the flag of a session imported
         * from another app's file, 0 on every row already held — version 1 never recorded where a
         * session came from;
         * `body_measurement` gains the flag of an entry imported from Health Connect, 0 on every
         * entry already held; `exercise` gains the nullable Health Connect activity of a movement.
         * Everything else is a new table, except the statements at the end: one spends the pet claim
         * of every session already finished, one marks the calories of every finished one without a
         * figure as cleared, and one per [VersionOneSeedActivities] entry gives a seeded cardio
         * exercise its activity — only an unrenamed seeded row, never a custom one.
         */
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
         * Version 3: the titan's life became a simulation, gear and habitats drop on level-ups and
         * achievements, gear is worn on the body, and the habitat is a backdrop.
         *
         * - `pet_state` is rebuilt with only `fuel` and `updated_at`, now the checkpoint
         *   `TitanSimulation` starts from. Energy, spirit and the chosen activity are dropped: the
         *   simulation works out what the titan does, and fuel is its one vital. The fuel is kept,
         *   pulled into range, and `updated_at` moves on by one millisecond, because a version 2
         *   feed wrote the row and its `pet_feed` meal in the same instant — the row already counts
         *   that meal, and a checkpoint counts only the meals *before* its moment.
         * - A titan's home, in `pet_loadout`'s `home` slot, becomes its `pet_backdrop`: the habitat
         *   drawn behind it. The place keys are the habitat keys, so `pet_unlock` keeps every
         *   unlock as it is.
         * - The other slots move onto the body: `face` becomes `eyes`, and `chest` becomes `neck`
         *   unless the pet already wears something on its neck, which keeps its place. `head`,
         *   `neck`, `back` and `hands` are body slots already.
         * - `pet_unlock` gains the drop that gave each piece (`origin`) and when the user first
         *   opened it in the inventory (`seen_at`). Every unlock already held was earned before
         *   drops, so it has no origin, and it was already on show, so it is seen as of its unlock.
         * - `unlock_drop` is created with a claim for every level from the second up to the user's
         *   and every achievement held, each dropping nothing and seen. Version 2 paid those
         *   milestones with its own unlocks, which `pet_unlock` keeps; without a claim the next
         *   drop step would roll them all again.
         *
         * Every pet, drop, meal and unlock is where it was. A new version rather than an edit of
         * [MIGRATION_1_2], because version 2 already sits on development and tester installs.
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
         * Version 4: a pet's evolution — `pet.branch`, the way it grew at the adult stage,
         * `pet.steadfast`, its mark for training three weeks in four up to the titan stage, and
         * `pet.form_seen`, the last form the user was shown it evolve into.
         *
         * Additive only: `branch` is nullable and `steadfast` defaults to 0, so every pet a version 3
         * install holds reads back with neither decided. The decision cannot be made here: it reads
         * the pet's training history through the domain's rules (`PetBranchRules`), which raw SQL
         * on a half-open database cannot run. `SettlePetEvolutionUseCase` makes it the next time
         * the app opens, for every pet already past the adult stage, and the tab draws the new form
         * from then on. A grown pet reads as its juvenile form until then.
         *
         * Self-contained and touching only `pet`, which [MIGRATION_2_3] leaves alone, so it was
         * written as a version 3 of its own and renumbered on top of the life simulation's.
         */
        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `pet` ADD COLUMN `branch` TEXT")
                db.execSQL("ALTER TABLE `pet` ADD COLUMN `steadfast` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `pet` ADD COLUMN `form_seen` TEXT")
                // What every pet past its hatchling stage was last shown as, as far as evolution
                // goes: its juvenile form. A grown pet's settled form then differs from it, and
                // the tab shows that evolution once instead of the pet changing in silence.
                db.execSQL(
                    "UPDATE `pet` SET `form_seen` = `species_id` || '.juvenile' WHERE `xp` >= ?",
                    arrayOf<Any>(XpCalculator.xpRequiredForLevel(PetStage.JUVENILE.fromLevel)),
                )
            }
        }

        /**
         * Every version bump beyond 1 must add its `Migration` here and a matching
         * test in the migration test suite. The database is deliberately *not*
         * built with a destructive fallback: a version bump without a migration
         * here throws at startup instead of silently wiping user history.
         */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
    }
}
