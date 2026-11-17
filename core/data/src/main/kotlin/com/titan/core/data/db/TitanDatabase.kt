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
import com.titan.core.data.db.dao.SessionExerciseDao
import com.titan.core.data.db.dao.SessionLootClaimDao
import com.titan.core.data.db.dao.SessionPetClaimDao
import com.titan.core.data.db.dao.SessionXpClaimDao
import com.titan.core.data.db.dao.SparDao
import com.titan.core.data.db.dao.TagDao
import com.titan.core.data.db.dao.UserProgressDao
import com.titan.core.data.db.dao.WorkoutSessionDao
import com.titan.core.data.db.dao.WorkoutSetDao
import com.titan.core.data.db.dao.WorkoutTemplateDao
import com.titan.core.data.db.entity.AchievementEntity
import com.titan.core.data.db.entity.BodyMeasurementEntity
import com.titan.core.data.db.entity.CollectedItemEntity
import com.titan.core.data.db.entity.ExerciseEntity
import com.titan.core.data.db.entity.ExerciseMuscleGroupEntity
import com.titan.core.data.db.entity.ExerciseTagEntity
import com.titan.core.data.db.entity.FoodSeenEntity
import com.titan.core.data.db.entity.MuscleGroupEntity
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.db.entity.PetFeedEntity
import com.titan.core.data.db.entity.PetLoadoutEntity
import com.titan.core.data.db.entity.PetPowerSnapshotEntity
import com.titan.core.data.db.entity.PetSparEntity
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
import com.titan.core.data.db.entity.UserProgressEntity
import com.titan.core.data.db.entity.WorkoutSessionEntity
import com.titan.core.data.db.entity.WorkoutSetEntity
import com.titan.core.data.db.entity.WorkoutTemplateEntity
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
        PetPowerSnapshotEntity::class,
        PetSparEntity::class,
        PetFeedEntity::class,
        FoodSeenEntity::class,
        PetUnlockEntity::class,
        SessionPetClaimEntity::class,
    ],
    version = 2,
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
    abstract fun sparDao(): SparDao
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
         * Version 2: the Titans milestone's tables, added once for the whole milestone.
         *
         * Additive only — new tables, plus a nullable `session_id` column and two indexes on
         * `collected_item` — so every row a version 1 install holds is where it was afterwards,
         * a drop from before the upgrade reading back with no session. The
         * statements are the ones Room generates for the entities (`schemas/2.json`), which
         * `DatabaseMigrationTest` holds this to.
         *
         * The statements write one kind of row: a `session_pet_claim` for every session already finished.
         * Those sessions were finished before any pet existed, so their claim is spent the way
         * `GrowPetUseCase` spends one with no pet to pay: without it, a later re-entry of their
         * cascade (a history import replaying them, a recovery pass) would bill the first pet
         * hatched for the whole of the history before it.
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
         * What [MIGRATION_1_2] runs, in order. One change to a version 1 table, and an additive
         * one: `collected_item` gains a nullable column, so every drop already held reads back
         * with no session, and two indexes. Everything else is a new table, except the last
         * statement, which spends the pet claim of every session already finished.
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
            "CREATE TABLE IF NOT EXISTS `pet_loadout` (`pet_id` INTEGER NOT NULL, `slot` TEXT NOT NULL, " +
                "`gear` TEXT NOT NULL, PRIMARY KEY(`pet_id`, `slot`), FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) " +
                "ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE TABLE IF NOT EXISTS `pet_power_snapshot` (`pet_id` INTEGER NOT NULL, `week_start` INTEGER NOT NULL, " +
                "`level` INTEGER NOT NULL, `power` INTEGER NOT NULL, PRIMARY KEY(`pet_id`, `week_start`), " +
                "FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE TABLE IF NOT EXISTS `pet_spar` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`pet_id` INTEGER NOT NULL, `rival` TEXT NOT NULL, `rival_week` INTEGER NOT NULL, `power` INTEGER NOT NULL, " +
                "`rival_power` INTEGER NOT NULL, `won` INTEGER NOT NULL, `rounds_won` INTEGER NOT NULL, " +
                "`rounds_lost` INTEGER NOT NULL, `fought_at` INTEGER NOT NULL, " +
                "FOREIGN KEY(`pet_id`) REFERENCES `pet`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )",
            "CREATE INDEX IF NOT EXISTS `index_pet_spar_pet_id` ON `pet_spar` (`pet_id`)",
            "INSERT INTO `session_pet_claim` (`session_id`) " +
                "SELECT `id` FROM `workout_session` WHERE `is_in_progress` = 0",
        )

        /**
         * Every version bump beyond 1 must add its `Migration` here and a matching
         * test in the migration test suite. The database is deliberately *not*
         * built with a destructive fallback: a version bump without a migration
         * here throws at startup instead of silently wiping user history.
         */
        val MIGRATIONS: Array<Migration> = arrayOf(MIGRATION_1_2)
    }
}
