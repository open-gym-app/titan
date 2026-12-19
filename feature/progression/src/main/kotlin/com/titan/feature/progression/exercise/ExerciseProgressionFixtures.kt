package com.titan.feature.progression.exercise

import com.titan.core.domain.model.AttemptSet
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseAttempt
import com.titan.core.domain.model.ExerciseEstimate
import com.titan.core.domain.model.ExerciseProgression
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.OneRepMaxFormula
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.TrainedExercise
import com.titan.core.domain.pr.OneRepMaxCalculator
import com.titan.feature.progression.stats.StatsTimeframe
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.math.roundToLong

/** The first session of the preview quarter. */
private val PREVIEW_START: LocalDate = LocalDate.of(2026, 2, 3)

/** The top set of each session, `weight kg × reps`. */
private val PREVIEW_TOP_SETS = listOf(
    72 to 5, 72 to 6, 75 to 5, 75 to 6, 77 to 5, 70 to 8,
    80 to 5, 80 to 6, 82 to 5, 85 to 4, 85 to 5, 92 to 3,
)

internal fun previewExercise(): Exercise =
    Exercise(
        id = PREVIEW_EXERCISE_ID,
        name = "Bench Press",
        type = ExerciseType.STRENGTH,
        equipmentType = EquipmentType.BARBELL,
    )

/** The full screen: twelve sessions, four records, one of them broken on the last of them. */
internal fun previewState(timeframe: StatsTimeframe = StatsTimeframe.DEFAULT): ExerciseProgressionUiState =
    ExerciseProgressionUiState(
        timeframe = timeframe,
        isLoading = false,
        exercise = previewExercise(),
        choices = previewChoices(),
        progression = previewProgression(),
    )

/** The chooser: no lift picked, a handful logged. */
internal fun previewChooserState(): ExerciseProgressionUiState =
    ExerciseProgressionUiState(isLoading = false, choices = previewChoices())

/** One session in the window, which is a table and no charts. */
internal fun previewSingleSessionState(): ExerciseProgressionUiState =
    previewState().copy(progression = previewProgression(sessions = 1))

/** A window the lift was not trained in, with its all-time records still above it. */
internal fun previewQuietState(): ExerciseProgressionUiState =
    previewState(timeframe = StatsTimeframe.WEEK).copy(progression = previewProgression(sessions = 0))

internal fun previewChoices(): List<TrainedExercise> =
    listOf(
        choice(id = PREVIEW_EXERCISE_ID, name = "Bench Press", sets = 142, week = 11),
        choice(id = 2, name = "Back Squat", sets = 128, week = 11),
        choice(id = 3, name = "Deadlift", sets = 96, week = 10),
        choice(id = 4, name = "Overhead Press", sets = 74, week = 10),
        choice(id = 5, name = "Barbell Row", sets = 68, week = 9),
    )

/** The readings, cut to [sessions] attempts. */
private fun previewProgression(sessions: Int = PREVIEW_TOP_SETS.size): ExerciseProgression {
    val attempts = previewAttempts().takeLast(sessions)
    val best = PREVIEW_TOP_SETS.maxBy { (weight, _) -> weight }
    val lastAttempt = previewAttempts().last()

    val records = mapOf(
        PrType.ESTIMATED_1RM to record(
            type = PrType.ESTIMATED_1RM,
            achievedAt = lastAttempt.firstSetAt,
            estimated1Rm = OneRepMaxCalculator
                .calculate(kilograms(best.first), best.second, OneRepMaxFormula.EPLEY)
                .roundToLong(),
        ),
        PrType.MAX_WEIGHT to record(
            type = PrType.MAX_WEIGHT,
            achievedAt = lastAttempt.firstSetAt,
            weight = kilograms(best.first),
        ),
        PrType.MAX_VOLUME to record(
            type = PrType.MAX_VOLUME,
            achievedAt = previewAttempts().first().firstSetAt,
            weight = previewAttempts().maxOf(ExerciseAttempt::volume),
        ),
    )

    return ExerciseProgression(
        attempts = attempts,
        estimates = attempts.mapNotNull { attempt ->
            val weight = attempt.topSet?.weight ?: return@mapNotNull null
            val reps = attempt.topSet?.reps ?: return@mapNotNull null
            ExerciseEstimate(
                finishedAt = attempt.finishedAt,
                estimate = OneRepMaxCalculator
                    .calculate(weight, reps, OneRepMaxFormula.EPLEY)
                    .roundToLong(),
            )
        },
        records = records,
        newRecords = attempts.lastOrNull()?.let { latest ->
            records.filterValues { it.achievedAt in latest.firstSetAt..latest.finishedAt }.keys
        }.orEmpty(),
        totalSets = PREVIEW_TOTAL_SETS,
    )
}

private fun previewAttempts(): List<ExerciseAttempt> =
    PREVIEW_TOP_SETS.mapIndexed { index, (weight, reps) ->
        val finishedAt = millisOn(PREVIEW_START.plusWeeks(index.toLong()))
        ExerciseAttempt(
            sessionId = index + 1L,
            finishedAt = finishedAt,
            sets = PREVIEW_SETS_PER_SESSION,
            volume = kilograms(weight) * reps * PREVIEW_SETS_PER_SESSION,
            topSet = AttemptSet(weight = kilograms(weight), reps = reps),
            firstSetAt = finishedAt - PREVIEW_SESSION_LENGTH_MILLIS,
        )
    }

private fun choice(
    id: Long,
    name: String,
    sets: Int,
    week: Int,
) = TrainedExercise(
    exerciseId = id,
    name = name,
    sets = sets,
    lastPerformedAt = millisOn(PREVIEW_START.plusWeeks(week.toLong())),
)

private fun record(
    type: PrType,
    achievedAt: Long,
    weight: Long? = null,
    estimated1Rm: Long? = null,
) = PersonalRecord(
    id = type.ordinal + 1L,
    exerciseId = PREVIEW_EXERCISE_ID,
    workoutSetId = type.ordinal + 1L,
    type = type,
    weight = weight,
    estimated1Rm = estimated1Rm,
    achievedAt = achievedAt,
)

/** Midday UTC on [date]. */
private fun millisOn(date: LocalDate): Long = date.atTime(LocalTime.NOON).toInstant(ZoneOffset.UTC).toEpochMilli()

private fun kilograms(value: Int): Long = value * MILLIGRAMS_PER_KILOGRAM

private const val PREVIEW_EXERCISE_ID = 1L
private const val MILLIGRAMS_PER_KILOGRAM = 1_000_000L
private const val PREVIEW_SETS_PER_SESSION = 4
private const val PREVIEW_TOTAL_SETS = 142
private const val PREVIEW_SESSION_LENGTH_MILLIS = 3_600_000L
