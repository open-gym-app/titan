package com.titan.core.data.db

import kotlin.random.Random

/**
 * A small history drawn from [random], holding what the aggregates have to tell apart: warm-ups, sets not completed,
 * figures missing or zero, an exercise twice in a session, sessions in progress, finished together, or finished before
 * 1970.
 */
class RandomHistory(
    private val db: TitanDatabase,
    private val random: Random,
) {

    val exerciseIds = mutableListOf<Long>()
    val sessionIds = mutableListOf<Long>()

    suspend fun seed(sessions: Int) {
        val muscles = db.muscleGroupDao().insertAll(List(MUSCLES) { muscleGroup("Muscle $it") })
        repeat(EXERCISES) { index ->
            val id = db.exerciseDao().insert(exercise("Exercise $index"))
            muscles.shuffled(random).take(random.nextInt(MUSCLES)).forEachIndexed { slot, muscle ->
                db.exerciseDao().addMuscleGroup(exerciseMuscleGroup(id, muscle, isPrimary = slot == 0))
            }
            exerciseIds += id
        }
        repeat(sessions) { addSession() }
    }

    suspend fun addSession(): Long {
        val finishedAt = random.nextLong(FIRST_DAY, LAST_DAY) * DAY_MILLIS + random.nextLong(2) * HOUR_MILLIS
        val inProgress = random.nextInt(8) == 0
        val id = db.workoutSessionDao().insert(
            session(
                isInProgress = inProgress,
                createdAt = finishedAt - random.nextLong(-1, 3) * HOUR_MILLIS,
                completedAt = finishedAt.takeUnless { inProgress || random.nextInt(20) == 0 },
            ),
        )
        repeat(random.nextInt(4)) { position ->
            val slot = db.sessionExerciseDao().insert(sessionExercise(id, exerciseIds.random(random), position))
            repeat(random.nextInt(5)) { number -> db.workoutSetDao().insert(set(slot, number + 1)) }
        }
        sessionIds += id
        return id
    }

    fun set(
        sessionExerciseId: Long,
        setNumber: Int,
    ) = workoutSet(
        sessionExerciseId = sessionExerciseId,
        setNumber = setNumber,
        isCompleted = random.nextInt(6) != 0,
        completedAt = random.nextLong(5),
        reps = random.nextInt(-1, 4).takeIf { it >= 0 },
        weight = random.nextLong(-1, 5).takeIf { it >= 0 },
        setType = if (random.nextInt(5) == 0) "WARMUP" else "NORMAL",
    ).copy(
        duration = random.nextLong(-1, 3).takeIf { it >= 0 },
        distance = random.nextLong(-1, 3).takeIf { it >= 0 },
    )

    companion object {
        const val DAY_MILLIS = 86_400_000L
        const val HOUR_MILLIS = 3_600_000L
        const val FIRST_DAY = -10L
        const val LAST_DAY = 400L
        private const val EXERCISES = 4
        private const val MUSCLES = 4
    }
}
