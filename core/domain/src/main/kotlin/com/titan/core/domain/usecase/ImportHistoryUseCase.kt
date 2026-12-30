package com.titan.core.domain.usecase

import com.titan.core.domain.backup.BackupLock
import com.titan.core.domain.backup.ImportSource
import com.titan.core.domain.healthconnect.HealthConnectBodySyncRequest
import com.titan.core.domain.healthconnect.HealthConnectBodySyncScheduler
import com.titan.core.domain.importer.ExerciseRef
import com.titan.core.domain.importer.ExistingTemplate
import com.titan.core.domain.importer.HistoryImportError
import com.titan.core.domain.importer.HistoryImportProgress
import com.titan.core.domain.importer.HistoryImportReport
import com.titan.core.domain.importer.HistoryParser
import com.titan.core.domain.importer.ImportBaseline
import com.titan.core.domain.importer.ImportContext
import com.titan.core.domain.importer.ImportPlan
import com.titan.core.domain.importer.ImportPlanner
import com.titan.core.domain.importer.ImportedHistory
import com.titan.core.domain.importer.ImportedPhoto
import com.titan.core.domain.importer.MAX_IMPORT_SETS
import com.titan.core.domain.importer.MAX_SOURCE_BYTES
import com.titan.core.domain.importer.ParseOutcome
import com.titan.core.domain.importer.ParseResult
import com.titan.core.domain.importer.PlannedWorkout
import com.titan.core.domain.importer.parseSafely
import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.CalorieSource
import com.titan.core.domain.model.ExerciseMuscleGroupLink
import com.titan.core.domain.model.SessionExerciseDraft
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.TemplateExerciseDraft
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.BodyMeasurementRepository
import com.titan.core.domain.repository.ExerciseRepository
import com.titan.core.domain.repository.HistoryImportRepository
import com.titan.core.domain.repository.ProgressPhotoRepository
import com.titan.core.domain.repository.SessionRepository
import com.titan.core.domain.repository.TemplateRepository
import com.titan.core.domain.time.Clock
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.first
import java.time.Instant

/**
 * Brings a training history from another app into Titan, alongside whatever the user already has. The parse blocks;
 * collect on a dispatcher where that is fine, as the backup screen does for a restore.
 */
class ImportHistoryUseCase(
    private val historyImportRepository: HistoryImportRepository,
    private val exerciseRepository: ExerciseRepository,
    private val sessionRepository: SessionRepository,
    private val templateRepository: TemplateRepository,
    private val bodyMeasurementRepository: BodyMeasurementRepository,
    private val progressPhotoRepository: ProgressPhotoRepository,
    private val completeSession: SessionCompletionPipeline,
    private val clock: Clock = Clock.SYSTEM,
    private val backupLock: BackupLock = BackupLock.SHARED,
    private val sessionLock: SessionLifecycleLock = SessionLifecycleLock.SHARED,
    private val maxSourceBytes: Long = MAX_SOURCE_BYTES,
    private val maxSets: Int = MAX_IMPORT_SETS,
    private val healthConnectBodySync: HealthConnectBodySyncScheduler? = null,
) {

    /** Parses [source] with [parser] and imports what it holds. */
    operator fun invoke(
        source: ImportSource,
        parser: HistoryParser,
        context: ImportContext,
    ): Flow<HistoryImportProgress> =
        channelFlow {
            send(HistoryImportProgress.Reading)
            val outcome = parser.parseSafely(source, context.copy(maxSets = maxSets), maxSourceBytes)
            val parsed = ((outcome as? ParseOutcome.Read)?.result as? ParseResult.Parsed)?.history
            send(if (parsed != null) import(parsed) else failed(outcome.refusal()))
        }

    /** Imports [history], which a caller has already parsed. */
    operator fun invoke(history: ImportedHistory): Flow<HistoryImportProgress> =
        channelFlow {
            send(HistoryImportProgress.Reading)
            send(import(history))
        }

    @Suppress("TooGenericExceptionCaught")
    private suspend fun ProducerScope<HistoryImportProgress>.import(history: ImportedHistory): HistoryImportProgress {
        if (history.isEmpty) return failed(HistoryImportError.NothingToImport)
        if (history.setCount > maxSets) return failed(HistoryImportError.TooManySets(maxSets))
        return try {
            backupLock.exclusively {
                val (plan, written) = sessionLock.withTransition {
                    historyImportRepository.atomically {
                        val sessions = sessionRepository.getAll().first()
                        val plan = ImportPlanner.plan(history, baseline(sessions))
                        plan to write(plan, sessions)
                    }
                }
                runCatching {
                    healthConnectBodySync?.requestSyncAll(
                        written.measurements.map { HealthConnectBodySyncRequest(it.id, it.createdAt) },
                    )
                }
                storePhotos(plan.photos, written.report)
            }.let(HistoryImportProgress::Complete)
        } catch (failure: CancellationException) {
            throw failure
        } catch (failure: Exception) {
            failed(HistoryImportError.StorageFailure(failure.message ?: failure::class.java.simpleName))
        }
    }

    /** What the device holds that the plan has to fit around, read inside the transaction. */
    private suspend fun baseline(sessions: List<WorkoutSession>): ImportBaseline {
        val templateExercises = templateRepository.getAllExercises().first().groupBy(TemplateExercise::templateId)
        return ImportBaseline(
            exercises = exerciseRepository.getAll().first(),
            muscleGroups = exerciseRepository.getMuscleGroups().first(),
            sessionStarts = sessions.filterNot(WorkoutSession::isImported).mapTo(HashSet(), WorkoutSession::createdAt),
            measurementTimes = bodyMeasurementRepository.getAll().first().mapTo(HashSet()) { it.createdAt },
            templates = templateRepository.getAll().first().map { template ->
                ExistingTemplate(
                    name = template.name,
                    exerciseIds = templateExercises[template.id].orEmpty().map(TemplateExercise::exerciseId),
                )
            },
            nowMillis = clock.nowMillis(),
            photoTimes = progressPhotoRepository.getAll().first().mapTo(HashSet()) { it.takenAt },
        )
    }

    /** Stores [photos] one at a time and answers with [report] counting them. */
    @Suppress("TooGenericExceptionCaught")
    private suspend fun ProducerScope<HistoryImportProgress>.storePhotos(
        photos: List<ImportedPhoto>,
        report: HistoryImportReport,
    ): HistoryImportReport {
        if (photos.isEmpty()) return report
        var stored = 0
        var failed = 0
        send(HistoryImportProgress.StoringPhotos(photosStored = 0, photosTotal = photos.size))
        photos.forEach { photo ->
            try {
                progressPhotoRepository.add(photo.source, takenAt = photo.takenAt, preferImageTime = false)
                stored++
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                failed++
            }
            send(HistoryImportProgress.StoringPhotos(photosStored = stored + failed, photosTotal = photos.size))
        }
        return report.copy(photosImported = stored, photosFailed = failed)
    }

    /**
     * Writes [plan] and replays its workouts among [existingSessions], answering with what landed and the measurements
     * as stored, with their ids.
     */
    private suspend fun ProducerScope<HistoryImportProgress>.write(
        plan: ImportPlan,
        existingSessions: List<WorkoutSession>,
    ): Written {
        val exerciseIds = plan.newExercises.map { new ->
            exerciseRepository.insert(
                exercise = new.exercise,
                muscleGroups = listOfNotNull(new.primaryMuscle?.let { ExerciseMuscleGroupLink(it, isPrimary = true) }),
            )
        }
        fun ExerciseRef.resolvedId(): Long =
            when (this) {
                is ExerciseRef.Existing -> id
                is ExerciseRef.New -> exerciseIds[index]
            }

        val measurements = plan.measurements.map { it.copy(id = bodyMeasurementRepository.insert(it)) }
        plan.templates.forEach { template ->
            templateRepository.insert(
                template = WorkoutTemplate(name = template.name),
                exercises = template.exercises.map { line ->
                    TemplateExerciseDraft(
                        exerciseId = line.exercise.resolvedId(),
                        sets = line.sets,
                        notes = line.notes,
                        supersetGroup = line.supersetGroup,
                    )
                },
            )
        }

        val replacedStarts = plan.workouts.mapTo(HashSet(), PlannedWorkout::startedAt)
        existingSessions
            .filter { it.isImported && it.createdAt in replacedStarts }
            .forEach { sessionRepository.delete(it.id) }

        val tally = ProgressionTally()
        replay(plan.workouts, existingSessions, tally) { workout -> insert(workout) { it.resolvedId() } }

        return Written(
            report = HistoryImportReport(
                workoutsImported = plan.workouts.size,
                setsImported = plan.setCount,
                exercisesMatched = plan.matchedExercises,
                exercisesCreated = plan.newExercises.size,
                templatesImported = plan.templates.size,
                measurementsImported = plan.measurements.size,
                skipped = plan.skipped,
                recordsSet = tally.records,
                xpEarned = tally.xp,
                achievementsUnlocked = tally.achievements,
                questsCompleted = tally.quests,
                collectiblesFound = tally.collectibles,
            ),
            measurements = measurements,
        )
    }

    /** Writes each of [workouts] with [insert] and runs the completion pipeline over it, in finishing order. */
    private suspend fun ProducerScope<HistoryImportProgress>.replay(
        workouts: List<PlannedWorkout>,
        existingSessions: List<WorkoutSession>,
        tally: ProgressionTally,
        insert: suspend (PlannedWorkout) -> Long,
    ) {
        val earliest = workouts.firstOrNull()?.finishedAt ?: return
        val existing = existingSessions.filter { session ->
            !session.isInProgress && !session.isImported && (session.completedAt ?: Long.MIN_VALUE) >= earliest
        }
        if (existing.isNotEmpty()) historyImportRepository.forgetRecordsOfSessionsFinishedFrom(earliest)

        val timeline = workouts.map { Replay.Imported(it) } + existing.map { Replay.Existing(it) }
        var written = 0
        progressInTransaction(HistoryImportProgress.Writing(workoutsWritten = 0, workoutsTotal = workouts.size))
        timeline.sortedWith(compareBy(Replay::finishedAt, Replay::startedAt)).forEach { entry ->
            when (entry) {
                is Replay.Imported -> {
                    val sessionId = insert(entry.workout)
                    tally.add(
                        completeSession(
                            sessionId,
                            Instant.ofEpochMilli(entry.finishedAt),
                            growsPet = false,
                            inTransaction = true,
                        ),
                        imported = true,
                    )
                    progressInTransaction(
                        HistoryImportProgress.Writing(workoutsWritten = ++written, workoutsTotal = workouts.size),
                    )
                }

                is Replay.Existing -> {
                    tally.add(
                        completeSession(
                            entry.session.id,
                            Instant.ofEpochMilli(entry.finishedAt),
                            inTransaction = true,
                        ),
                        imported = false,
                    )
                }
            }
        }
    }

    /** Reports [progress] from inside the import's transaction without ever waiting for the collector to take it. */
    private fun ProducerScope<HistoryImportProgress>.progressInTransaction(progress: HistoryImportProgress) {
        trySend(progress)
    }

    /** Writes [workout] as a finished session with its exercises and sets, returning its id. */
    private suspend fun insert(
        workout: PlannedWorkout,
        idOf: (ExerciseRef) -> Long,
    ): Long {
        val sessionId = sessionRepository.insert(
            WorkoutSession(
                name = workout.name,
                completedAt = workout.finishedAt,
                isInProgress = false,
                lastActiveAt = workout.finishedAt,
                notes = workout.notes,
                calories = workout.calories,
                caloriesSource = workout.calories?.let { CalorieSource.IMPORT },
                rating = workout.rating,
                createdAt = workout.startedAt,
                updatedAt = workout.finishedAt,
                importedFromFile = true,
            ),
        )
        val sessionExerciseIds = sessionRepository.insertExercises(
            sessionId = sessionId,
            exercises = workout.exercises.map { line ->
                SessionExerciseDraft(
                    exerciseId = idOf(line.exercise),
                    supersetGroup = line.supersetGroup,
                    notes = line.notes,
                )
            },
            createdAt = workout.startedAt,
        )
        sessionRepository.insertSets(
            workout.exercises.zip(sessionExerciseIds) { line, id -> line.sets.map { it.copy(sessionExerciseId = id) } }
                .flatten(),
        )
        return sessionId
    }

    private fun failed(error: HistoryImportError) = HistoryImportProgress.Failed(error)

    /** Why [this] outcome is not a history to import. */
    private fun ParseOutcome.refusal(): HistoryImportError =
        when (this) {
            is ParseOutcome.TooLarge -> HistoryImportError.TooLarge(limitBytes)

            is ParseOutcome.TooManySets -> HistoryImportError.TooManySets(limitSets)

            is ParseOutcome.Unreadable -> HistoryImportError.Unreadable(reason)

            is ParseOutcome.Read -> when (val read = result) {
                ParseResult.NotRecognised -> HistoryImportError.NotRecognised
                is ParseResult.Malformed -> HistoryImportError.Malformed(read.reason)
                is ParseResult.Parsed -> error("a parsed history is not a refusal")
            }
        }

    /** One entry of the replay's timeline. */
    private sealed interface Replay {
        val finishedAt: Long
        val startedAt: Long

        data class Imported(val workout: PlannedWorkout) : Replay {
            override val finishedAt get() = workout.finishedAt
            override val startedAt get() = workout.startedAt
        }

        /** A finished session already on the device; its `completedAt` is non-null by the filter. */
        data class Existing(val session: WorkoutSession) : Replay {
            override val finishedAt get() = checkNotNull(session.completedAt)
            override val startedAt get() = session.createdAt
        }
    }

    /**
     * What [write] stored: the report, and the measurements with the ids the store gave them, for the Health Connect
     * passes asked for once the transaction has committed.
     */
    private data class Written(
        val report: HistoryImportReport,
        val measurements: List<BodyMeasurement>,
    )

    /** The replay's earnings, summed across every pipeline run. */
    private class ProgressionTally {
        var records = 0
        var xp = 0L
        var achievements = 0
        var quests = 0
        var collectibles = 0

        fun add(
            progression: SessionProgression,
            imported: Boolean,
        ) {
            progression.failures.firstOrNull()?.let { failure ->
                throw IllegalStateException(
                    "replaying session ${progression.sessionId} failed at ${failure.step}: " +
                        (failure.cause.message ?: failure.cause::class.java.simpleName),
                    failure.cause,
                )
            }
            if (imported) records += progression.recordsBroken.size
            xp += progression.xpAwarded
            achievements += progression.achievementsUnlocked.size
            quests += progression.questsCompleted.size
            if (progression.lootDropped != null) collectibles++
        }
    }
}
