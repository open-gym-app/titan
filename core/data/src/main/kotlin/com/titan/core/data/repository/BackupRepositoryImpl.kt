package com.titan.core.data.repository

import android.database.sqlite.SQLiteDiskIOException
import android.database.sqlite.SQLiteException
import android.database.sqlite.SQLiteFullException
import android.database.sqlite.SQLiteReadOnlyDatabaseException
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.titan.core.data.db.TitanDatabase
import com.titan.core.data.db.withRollupDeferred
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
 * The database as rows: paged reads for an export, one transactional replace for an import. The wipe is a `DELETE` per
 * table inside that transaction. Foreign keys stay enforced.
 */
@Singleton
class BackupRepositoryImpl @Inject constructor(
    private val database: TitanDatabase,
    @param:IoDispatcher private val ioDispatcher: CoroutineDispatcher,
) : BackupRepository {

    private val dao get() = database.backupDao()

    /** A `COUNT(*)` per table. The interpolated name comes from a closed enum. */
    override suspend fun rowCounts(): Map<BackupTable, Long> =
        withContext(ioDispatcher) {
            BackupTable.entries.associateWith { table ->
                dao.count(SimpleSQLiteQuery("SELECT COUNT(*) FROM `${table.tableName}`"))
            }
        }

    /** Runs [block] in a Room transaction. App writes wait until it returns; reads don't. */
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
            var deviceFailure: SQLiteException? = null
            try {
                database.withTransaction {
                    try {
                        database.withRollupDeferred {
                            deleteEverything()
                            insertEverything(document, Insertion(onTableWritten))
                        }
                    } catch (failure: SQLiteException) {
                        if (failure.isDeviceFailure()) deviceFailure = failure
                        throw failure
                    }
                }
            } catch (failure: SQLiteException) {
                val cause = deviceFailure ?: failure.takeIf { it.isDeviceFailure() }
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

    /** Whether the device failed. */
    private fun SQLiteException.isDeviceFailure(): Boolean =
        this is SQLiteFullException || this is SQLiteDiskIOException || this is SQLiteReadOnlyDatabaseException

    /** Empties every table, children before parents, including `health_connect_body_import`. */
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

    /** Inserts every table in [BackupTable] order, reporting the running total. */
    private suspend fun insertEverything(
        document: ExportDocument,
        into: Insertion,
    ) {
        insertCatalogueAndHistory(document, into)
        insertProgressAndSpoils(document, into)
    }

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

    /** Counts the rows inserted so far. */
    private class Insertion(private val report: suspend (BackupTable, Long) -> Unit) {

        private var written = 0L

        /** Inserts [rows] into [table] in chunks, reporting after each one, and once for an empty table. */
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

        const val INSERT_CHUNK = 500
    }
}
