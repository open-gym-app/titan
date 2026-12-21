package com.titan.core.data.repository

import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteReadOnlyDatabaseException
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.di.IoDispatcher
import com.titan.core.data.mapper.toEntity
import com.titan.core.data.mapper.toRow
import com.titan.core.domain.backup.BackupConstraintException
import com.titan.core.domain.backup.model.BackupRow
import com.titan.core.domain.backup.model.BackupTable
import com.titan.core.domain.backup.model.ExportDocument
import com.titan.core.domain.repository.BackupRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The database as rows: paged reads for an export, and one transactional replace for an import.
 *
 * ### The wipe is inside the transaction, and `clearAllTables` therefore is not used
 *
 * `LocalDataRepositoryImpl.deleteAll` — the settings screen's "delete all data" — calls
 * `RoomDatabase.clearAllTables`, which is right for it: it reclaims the space with a `VACUUM`
 * and replays the seed afterwards so the device is left with a working exercise library.
 * Neither is usable here.
 *
 * `VACUUM` cannot run inside a transaction, and the wipe has to be inside one: an import that
 * cleared the tables, committed, and *then* failed to insert would leave a device with no data
 * and a file it has already been told is bad. The whole point of
 * [BackupRepository.replaceAll]'s signature — document in, no separate wipe — is that there is
 * no such state. The seed replay is wrong for a different reason: the file carries the whole
 * exercise catalogue, so replaying the seed first would leave every seeded row the *file* does
 * not contain still in the table, and "replace" would quietly become "replace, plus whatever
 * this build ships with".
 *
 * What is left is a `DELETE FROM` per table, which is what the five backup DAOs' delete
 * methods are. They cannot drift from the schema in the way the issue behind this warns about,
 * because they are `@Query` statements Room parses against the entities: a table renamed and
 * not renamed here fails the build, and a table added and not added here fails
 * `ExportSchemaTest`, which reads the exported schema and asserts [BackupTable] lists exactly
 * what `TitanDatabase` declares.
 *
 * ### Order, not `defer_foreign_keys`
 *
 * Foreign keys stay enforced for the whole restore. Deletes run in [BackupTable.DELETE_ORDER] —
 * the declaration order reversed, so every child is emptied before its parent — and inserts run
 * in [BackupTable.entries] order, which is dependency order. Referential integrity therefore
 * holds at every point of the transaction rather than only at its commit, which means a bug in
 * the ordering surfaces as a failed test rather than as a pragma quietly covering for it.
 *
 * ### Cancellation is safe, and is left alone
 *
 * No [kotlinx.coroutines.NonCancellable] here, unlike `deleteAll`. Everything destructive is
 * inside the one transaction, so a cancelled import rolls back and the database is exactly as
 * it was — there is no half-applied state to protect against. The two steps that *do* happen
 * outside it, clearing the live session and restoring the settings, belong to `ImportUseCase`
 * and are documented there.
 */
@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val database: TitanDatabase,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupRepository {

    /*
     * Reached through the database rather than injected beside it, as `LocalDataRepositoryImpl`
     * does: the two would always be the same database, and a constructor that takes both
     * invites the day they are not.
     */
    private val dao get() = database.backupDao()

    /**
     * A `COUNT(*)` per table, run as raw SQL rather than as twenty more DAO methods.
     *
     * The table name is interpolated, which is safe here and only here: it comes from
     * [BackupTable], a closed enum of SQLite identifiers with no user input anywhere near it.
     * The alternative is twenty `@Query("SELECT COUNT(*) FROM …")` declarations that no
     * screen reads, spread across five interfaces already at their method budget, to produce
     * one integer each.
     */
    override suspend fun rowCounts(): Map<BackupTable, Long> =
        withContext(ioDispatcher) {
            BackupTable.entries.associateWith { table ->
                dao.count(SimpleSQLiteQuery("SELECT COUNT(*) FROM `${table.tableName}`"))
            }
        }

    /**
     * A Room transaction around [block], which is what gives every read in it one snapshot.
     *
     * Room opens it on the writer connection, so it also holds back the app's writes until
     * [block] returns. That is more than a snapshot needs, and it is what Room's transaction
     * gives over the platform database. Readers on Room's other connections are not held back,
     * so every screen keeps drawing while an export runs; a write waits for the export to
     * finish, seconds at the target scale, and is not lost.
     *
     * Every DAO call inside is a `suspend` call, so Room routes it onto the thread holding the
     * transaction even from inside the `withContext` each read here switches to.
     */
    override suspend fun <T> readConsistently(block: suspend () -> T): T = database.withTransaction { block() }

    override suspend fun readPage(
        table: BackupTable,
        offset: Int,
        limit: Int,
    ): List<BackupRow> =
        withContext(ioDispatcher) {
            when (table) {
                BackupTable.MUSCLE_GROUP -> dao.readMuscleGroups(limit, offset).map { it.toRow() }

                BackupTable.TAG -> dao.readTags(limit, offset).map { it.toRow() }

                BackupTable.EXERCISE -> dao.readExercises(limit, offset).map { it.toRow() }

                BackupTable.EXERCISE_MUSCLE_GROUP ->
                    dao.readExerciseMuscleGroups(limit, offset).map { it.toRow() }

                BackupTable.EXERCISE_TAG -> dao.readExerciseTags(limit, offset).map { it.toRow() }

                BackupTable.WORKOUT_TEMPLATE -> dao.readTemplates(limit, offset).map { it.toRow() }

                BackupTable.TEMPLATE_EXERCISE -> dao.readTemplateExercises(limit, offset).map { it.toRow() }

                BackupTable.TEMPLATE_SET -> dao.readTemplateSets(limit, offset).map { it.toRow() }

                BackupTable.WORKOUT_SESSION -> dao.readSessions(limit, offset).map { it.toRow() }

                BackupTable.SESSION_EXERCISE -> dao.readSessionExercises(limit, offset).map { it.toRow() }

                BackupTable.WORKOUT_SET -> dao.readSets(limit, offset).map { it.toRow() }

                BackupTable.PERSONAL_RECORD -> dao.readPersonalRecords(limit, offset).map { it.toRow() }

                BackupTable.BODY_MEASUREMENT -> dao.readBodyMeasurements(limit, offset).map { it.toRow() }

                BackupTable.DELETED_HEALTH_CONNECT_SESSION ->
                    dao.readDeletedHealthConnectSessions(limit, offset).map { it.toRow() }

                BackupTable.SESSION_XP_CLAIM -> dao.readXpClaims(limit, offset).map { it.toRow() }

                BackupTable.SESSION_LOOT_CLAIM -> dao.readLootClaims(limit, offset).map { it.toRow() }

                BackupTable.SESSION_PET_CLAIM -> dao.readPetClaims(limit, offset).map { it.toRow() }

                BackupTable.USER_PROGRESS -> dao.readUserProgress(limit, offset).map { it.toRow() }

                BackupTable.ACHIEVEMENT -> dao.readAchievements(limit, offset).map { it.toRow() }

                BackupTable.QUEST_COMPLETION -> dao.readQuestCompletions(limit, offset).map { it.toRow() }

                BackupTable.COLLECTED_ITEM -> dao.readCollectedItems(limit, offset).map { it.toRow() }

                BackupTable.PET -> dao.readPets(limit, offset).map { it.toRow() }

                BackupTable.PET_STATE -> dao.readPetStates(limit, offset).map { it.toRow() }

                BackupTable.PET_LOADOUT -> dao.readPetLoadouts(limit, offset).map { it.toRow() }

                BackupTable.PET_FEED -> dao.readPetFeeds(limit, offset).map { it.toRow() }

                BackupTable.FOOD_SEEN -> dao.readFoodSeen(limit, offset).map { it.toRow() }

                BackupTable.PET_UNLOCK -> dao.readPetUnlocks(limit, offset).map { it.toRow() }

                BackupTable.PET_BACKDROP -> dao.readPetBackdrops(limit, offset).map { it.toRow() }

                BackupTable.UNLOCK_DROP -> dao.readUnlockDrops(limit, offset).map { it.toRow() }
            }
        }

    override suspend fun replaceAll(
        document: ExportDocument,
        onTableWritten: suspend (BackupTable, Long) -> Unit,
    ) {
        withContext(ioDispatcher) {
            // The device's own failures, kept as they are thrown: SQLite answers a full disk by
            // rolling the whole transaction back itself, so Room's `ROLLBACK` then fails with
            // "no transaction is active" and that failure, not this one, is what leaves
            // `withTransaction`.
            var deviceFailure: SQLiteException? = null
            try {
                database.withTransaction {
                    try {
                        deleteEverything()
                        insertEverything(document, Insertion(onTableWritten))
                    } catch (failure: SQLiteException) {
                        if (failure.isDeviceFailure()) deviceFailure = failure
                        throw failure
                    }
                }
            } catch (failure: SQLiteException) {
                // The transaction has already rolled back by the time this is reached, so the
                // database is exactly as it was. Wrapped rather than propagated because
                // `:core:domain` has no SQLite on its classpath and could otherwise only catch
                // this as `Exception` — which would report a programming error to the user as a
                // corrupt backup file.
                val cause = deviceFailure ?: failure.takeIf { it.isDeviceFailure() }
                // `BackupValidator` refuses everything the schema can express before the wipe,
                // so a constraint failure is the backstop for one it does not model, not the
                // mechanism.
                throw if (cause != null) {
                    IOException(
                        cause.message,
                        cause,
                    )
                } else {
                    BackupConstraintException(failure.message.orEmpty(), failure)
                }
            }
        }
    }

    /**
     * Whether this is the device rather than the document: a full disk, a failing one, a
     * database it can no longer write. Reported as what it is rather than as a row the file got
     * wrong, which would send the user looking for a better backup instead of for free space.
     */
    private fun SQLiteException.isDeviceFailure(): Boolean =
        this is SQLiteFullException || this is SQLiteDiskIOException || this is SQLiteReadOnlyDatabaseException

    /**
     * Empties every table, children before parents, so no delete trips a `RESTRICT`.
     *
     * That includes `health_connect_body_import`, which no document carries: it names the Health
     * Connect records imported into the history being replaced, and the restored history may
     * predate some of them, which the next import must then be free to bring in again.
     */
    private suspend fun deleteEverything() {
        dao.deleteHealthConnectBodyImports()
        for (table in BackupTable.DELETE_ORDER) {
            when (table) {
                BackupTable.MUSCLE_GROUP -> dao.deleteMuscleGroups()
                BackupTable.TAG -> dao.deleteTags()
                BackupTable.EXERCISE -> dao.deleteExercises()
                BackupTable.EXERCISE_MUSCLE_GROUP -> dao.deleteExerciseMuscleGroups()
                BackupTable.EXERCISE_TAG -> dao.deleteExerciseTags()
                BackupTable.WORKOUT_TEMPLATE -> dao.deleteTemplates()
                BackupTable.TEMPLATE_EXERCISE -> dao.deleteTemplateExercises()
                BackupTable.TEMPLATE_SET -> dao.deleteTemplateSets()
                BackupTable.WORKOUT_SESSION -> dao.deleteSessions()
                BackupTable.SESSION_EXERCISE -> dao.deleteSessionExercises()
                BackupTable.WORKOUT_SET -> dao.deleteSets()
                BackupTable.PERSONAL_RECORD -> dao.deletePersonalRecords()
                BackupTable.BODY_MEASUREMENT -> dao.deleteBodyMeasurements()
                BackupTable.DELETED_HEALTH_CONNECT_SESSION -> dao.deleteDeletedHealthConnectSessions()
                BackupTable.SESSION_XP_CLAIM -> dao.deleteXpClaims()
                BackupTable.SESSION_LOOT_CLAIM -> dao.deleteLootClaims()
                BackupTable.SESSION_PET_CLAIM -> dao.deletePetClaims()
                BackupTable.USER_PROGRESS -> dao.deleteUserProgress()
                BackupTable.ACHIEVEMENT -> dao.deleteAchievements()
                BackupTable.QUEST_COMPLETION -> dao.deleteQuestCompletions()
                BackupTable.COLLECTED_ITEM -> dao.deleteCollectedItems()
                BackupTable.PET -> dao.deletePets()
                BackupTable.PET_STATE -> dao.deletePetStates()
                BackupTable.PET_LOADOUT -> dao.deletePetLoadouts()
                BackupTable.PET_FEED -> dao.deletePetFeeds()
                BackupTable.FOOD_SEEN -> dao.deleteFoodSeen()
                BackupTable.PET_UNLOCK -> dao.deletePetUnlocks()
                BackupTable.PET_BACKDROP -> dao.deletePetBackdrops()
                BackupTable.UNLOCK_DROP -> dao.deleteUnlockDrops()
            }
        }
    }

    /**
     * Inserts every table in dependency order, reporting the running total as it goes: the
     * catalogue and the history first, then what the history earned. Two halves only to keep
     * each one readable; the order across them is [BackupTable]'s, as within them.
     */
    private suspend fun insertEverything(
        document: ExportDocument,
        into: Insertion,
    ) {
        insertCatalogueAndHistory(document, into)
        insertProgressAndSpoils(document, into)
    }

    /** [BackupTable.MUSCLE_GROUP] through [BackupTable.DELETED_HEALTH_CONNECT_SESSION]. */
    private suspend fun insertCatalogueAndHistory(
        document: ExportDocument,
        into: Insertion,
    ) {
        into.table(BackupTable.MUSCLE_GROUP, document.muscleGroup, dao::insertMuscleGroups) { it.toEntity() }
        into.table(BackupTable.TAG, document.tag, dao::insertTags) { it.toEntity() }
        into.table(BackupTable.EXERCISE, document.exercise, dao::insertExercises) { it.toEntity() }
        into.table(
            BackupTable.EXERCISE_MUSCLE_GROUP,
            document.exerciseMuscleGroup,
            dao::insertExerciseMuscleGroups,
        ) { it.toEntity() }
        into.table(BackupTable.EXERCISE_TAG, document.exerciseTag, dao::insertExerciseTags) { it.toEntity() }
        into.table(BackupTable.WORKOUT_TEMPLATE, document.workoutTemplate, dao::insertTemplates) { it.toEntity() }
        into.table(
            BackupTable.TEMPLATE_EXERCISE,
            document.templateExercise,
            dao::insertTemplateExercises,
        ) { it.toEntity() }
        into.table(BackupTable.TEMPLATE_SET, document.templateSet, dao::insertTemplateSets) { it.toEntity() }
        into.table(BackupTable.WORKOUT_SESSION, document.workoutSession, dao::insertSessions) { it.toEntity() }
        into.table(
            BackupTable.SESSION_EXERCISE,
            document.sessionExercise,
            dao::insertSessionExercises,
        ) { it.toEntity() }
        into.table(BackupTable.WORKOUT_SET, document.workoutSet, dao::insertSets) { it.toEntity() }
        into.table(
            BackupTable.PERSONAL_RECORD,
            document.personalRecord,
            dao::insertPersonalRecords,
        ) { it.toEntity() }
        into.table(
            BackupTable.BODY_MEASUREMENT,
            document.bodyMeasurement,
            dao::insertBodyMeasurements,
        ) { it.toEntity() }
        into.table(
            BackupTable.DELETED_HEALTH_CONNECT_SESSION,
            document.deletedHealthConnectSession,
            dao::insertDeletedHealthConnectSessions,
        ) { it.toEntity() }
    }

    /** [BackupTable.SESSION_XP_CLAIM] through [BackupTable.UNLOCK_DROP]. */
    private suspend fun insertProgressAndSpoils(
        document: ExportDocument,
        into: Insertion,
    ) {
        into.table(BackupTable.SESSION_XP_CLAIM, document.sessionXpClaim, dao::insertXpClaims) { it.toEntity() }
        into.table(
            BackupTable.SESSION_LOOT_CLAIM,
            document.sessionLootClaim,
            dao::insertLootClaims,
        ) { it.toEntity() }
        into.table(BackupTable.SESSION_PET_CLAIM, document.sessionPetClaim, dao::insertPetClaims) { it.toEntity() }
        into.table(BackupTable.USER_PROGRESS, document.userProgress, dao::insertUserProgress) { it.toEntity() }
        into.table(BackupTable.ACHIEVEMENT, document.achievement, dao::insertAchievements) { it.toEntity() }
        into.table(
            BackupTable.QUEST_COMPLETION,
            document.questCompletion,
            dao::insertQuestCompletions,
        ) { it.toEntity() }
        into.table(
            BackupTable.COLLECTED_ITEM,
            document.collectedItem,
            dao::insertCollectedItems,
        ) { it.toEntity() }
        into.table(BackupTable.PET, document.pet, dao::insertPets) { it.toEntity() }
        into.table(BackupTable.PET_STATE, document.petState, dao::insertPetStates) { it.toEntity() }
        into.table(BackupTable.PET_LOADOUT, document.petLoadout, dao::insertPetLoadouts) { it.toEntity() }
        into.table(BackupTable.PET_BACKDROP, document.petBackdrop, dao::insertPetBackdrops) { it.toEntity() }
        into.table(BackupTable.PET_FEED, document.petFeed, dao::insertPetFeeds) { it.toEntity() }
        into.table(BackupTable.FOOD_SEEN, document.foodSeen, dao::insertFoodSeen) { it.toEntity() }
        into.table(BackupTable.PET_UNLOCK, document.petUnlock, dao::insertPetUnlocks) { it.toEntity() }
        into.table(BackupTable.UNLOCK_DROP, document.unlockDrop, dao::insertUnlockDrops) { it.toEntity() }
    }

    /**
     * The running insert, and the only thing that knows how many rows have gone in.
     *
     * A tiny class rather than a `var` threaded through twenty calls: the total has to survive
     * every table, and a helper that took it and returned it would put the same local on both
     * ends of twenty assignments, where dropping one is a silent progress bug.
     */
    private class Insertion(private val report: suspend (BackupTable, Long) -> Unit) {

        private var written = 0L

        /**
         * Inserts [rows] into [table] in chunks, reporting after each one — so a 50,000-row
         * table moves the progress bar a hundred times rather than once, and SQLite is handed a
         * batch it can bind rather than one statement with fifty thousand rows of arguments.
         *
         * An empty table still reports once, so a caller drawing "restoring <table>…" names
         * every table rather than skipping the ones that happen to be empty.
         */
        suspend fun <R, E> table(
            table: BackupTable,
            rows: List<R>,
            insert: suspend (List<E>) -> Unit,
            toEntity: (R) -> E,
        ) {
            if (rows.isEmpty()) {
                report(table, written)
                return
            }
            for (chunk in rows.chunked(INSERT_CHUNK)) {
                insert(chunk.map(toEntity))
                written += chunk.size
                report(table, written)
            }
        }
    }

    private companion object {

        /**
         * Rows per `@Insert` call.
         *
         * Room binds a batch in one prepared statement, so the figure trades statement size
         * against round trips; five hundred keeps both small and matches
         * `ExportUseCase.DEFAULT_PAGE_SIZE`, so a document exported in pages of five hundred is
         * restored in inserts of five hundred. Nothing depends on it — the result is identical
         * at any chunk size, which the round-trip test relies on by not setting it.
         */
        const val INSERT_CHUNK = 500
    }
}
