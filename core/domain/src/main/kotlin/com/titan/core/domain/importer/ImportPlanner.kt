package com.titan.core.domain.importer

import com.titan.core.domain.model.BodyMeasurement
import com.titan.core.domain.model.EquipmentType
import com.titan.core.domain.model.Exercise
import com.titan.core.domain.model.ExerciseType
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.UserPreferences
import com.titan.core.domain.model.WorkoutSession
import com.titan.core.domain.model.WorkoutSet
import com.titan.core.domain.superset.Supersets
import com.titan.core.domain.validation.BodyMeasurementValidator
import com.titan.core.domain.validation.SessionEffortValidator
import com.titan.core.domain.validation.SetValidator

/**
 * Decides what an [ImportedHistory] becomes on this device: the one place an import applies Titan's rules, for every
 * source at once.
 */
object ImportPlanner {

    /**
     * Two minutes a set, for a workout whose source records no duration: the thirty seconds of work and ninety of rest
     * `TemplateDuration` prices a set at with the app's default rest.
     */
    const val ESTIMATED_SECONDS_PER_SET = 120L

    /**
     * Past a day, a recorded duration is a timer somebody forgot to stop, not a workout, and an estimate is the closer
     * reading.
     */
    const val MAX_WORKOUT_SECONDS = 24L * 60 * 60

    private const val MILLIS_PER_SECOND = 1_000L

    private val CALORIES = SessionEffortValidator.CALORIES_MIN..SessionEffortValidator.CALORIES_MAX
    private val RATINGS = SessionEffortValidator.RATING_MIN..SessionEffortValidator.RATING_MAX
    private val HEART_RATES = SetValidator.HEART_RATE_MIN_BPM..SetValidator.HEART_RATE_MAX_BPM
    private val RESTS = SetValidator.REST_MIN_SECONDS..SetValidator.REST_MAX_SECONDS

    /** Plans [history] against [baseline]. Pure, and never throws for anything [history] holds. */
    fun plan(
        history: ImportedHistory,
        baseline: ImportBaseline,
    ): ImportPlan = Planning(history, baseline).run()

    /** How an exercise is logged, read off the shapes of every set recorded against it. */
    internal fun inferType(shapes: List<SetShape>): ExerciseType =
        ShapeTally().apply { shapes.forEach { add(it.reps, it.duration, it.distance) } }.type()

    /** The dimensions a set carries, whatever it is a set of. */
    internal data class SetShape(
        val reps: Int?,
        val duration: Long?,
        val distance: Long?,
    )

    /** [inferType]'s evidence, counted as the sets go by. */
    internal class ShapeTally {
        private var counted = 0
        private var timed = 0
        private var distance = false

        fun add(
            reps: Int?,
            duration: Long?,
            distance: Long?,
        ) {
            when {
                reps.isPositive() -> counted++
                duration.isPositive() -> timed++
            }
            this.distance = this.distance || distance.isPositive()
        }

        /** Whether more of the sets are timed than counted: [type] is not [ExerciseType.STRENGTH]. */
        val isTimed: Boolean get() = timed > counted

        fun type(): ExerciseType =
            when {
                counted >= timed -> ExerciseType.STRENGTH
                distance -> ExerciseType.ENDURANCE
                else -> ExerciseType.ISOMETRIC
            }
    }

    private class Planning(
        private val history: ImportedHistory,
        private val baseline: ImportBaseline,
    ) {
        private val now = baseline.nowMillis
        private val matcher = ExerciseMatcher(baseline.exercises)
        private val types: Map<ImportedExercise, ExerciseType> = inferTypes()

        private val refs = HashMap<ImportedExercise, ExerciseRef?>()
        private val newExercises = mutableListOf<NewExercise>()
        private val newByIdentity = HashMap<Triple<String, EquipmentType, ExerciseType>, Int>()

        private var skips = ImportSkips()

        fun run(): ImportPlan {
            val workouts = planWorkouts()
            val templates = planTemplates()
            history.exercises.forEach(::resolve)
            val measurements = planMeasurements()
            val photos = planPhotos()

            return ImportPlan(
                newExercises = newExercises.toList(),
                workouts = workouts,
                templates = templates,
                measurements = measurements,
                matchedExercises = refs.values.filterIsInstance<ExerciseRef.Existing>().distinct().size,
                skipped = skips,
                photos = photos,
            )
        }

        // exercises

        private fun inferTypes(): Map<ImportedExercise, ExerciseType> {
            val shapes = HashMap<ImportedExercise, ShapeTally>()
            history.workouts.forEach { workout ->
                workout.exercises.forEach { line ->
                    val tally = shapes.getOrPut(line.exercise, ::ShapeTally)
                    line.sets.forEach { tally.add(it.reps, it.duration, it.distance) }
                }
            }
            history.templates.forEach { template ->
                template.exercises.forEach { line ->
                    val tally = shapes.getOrPut(line.exercise, ::ShapeTally)
                    line.sets.forEach { tally.add(it.reps, it.duration, it.distance) }
                }
            }
            history.exercises.forEach { shapes.getOrPut(it, ::ShapeTally) }
            return shapes.mapValues { (exercise, tally) -> exercise.type ?: tally.type() }
        }

        /** Every exercise the history names is a key of [types], which already prefers its own. */
        private fun typeOf(exercise: ImportedExercise): ExerciseType = types.getValue(exercise)

        /**
         * The exercise [imported] resolves to, decided once per source exercise; null when it matches nothing and has
         * no usable name to create one under.
         */
        private fun resolve(imported: ImportedExercise): ExerciseRef? {
            if (imported in refs) return refs[imported]
            val type = typeOf(imported)
            val ref = matcher.match(imported, type)?.let { ExerciseRef.Existing(it.id) } ?: create(imported, type)
            refs[imported] = ref
            return ref
        }

        /** A new custom exercise for [imported], or the one already planned for the same name, equipment and type. */
        private fun create(
            imported: ImportedExercise,
            type: ExerciseType,
        ): ExerciseRef.New? {
            val name = cleanName(imported.name) ?: return null
            val equipment = imported.equipment ?: EquipmentType.OTHER
            val identity = Triple(ExerciseMatcher.normalised(name), equipment, type)
            val index = newByIdentity.getOrPut(identity) {
                newExercises += NewExercise(
                    exercise = Exercise(
                        name = name,
                        type = type,
                        equipmentType = equipment,
                        defaultRest = imported.defaultRestSeconds
                            ?.takeIf { it in 1..UserPreferences.MAX_REST_DURATION.inWholeSeconds },
                        notes = cleanNotes(imported.notes),
                        isCustom = true,
                    ),
                    primaryMuscle = imported.primaryMuscle?.trim()?.let { hint ->
                        baseline.muscleGroups.firstOrNull { it.name.equals(hint, ignoreCase = true) }
                    },
                )
                newExercises.lastIndex
            }
            return ExerciseRef.New(index)
        }

        // workouts

        private fun planWorkouts(): List<PlannedWorkout> {
            val starts = baseline.sessionStarts.toHashSet()
            val planned = history.workouts
                .sortedBy(ImportedWorkout::startedAt)
                .mapNotNull { workout ->
                    when {
                        workout.startedAt !in 0..now -> {
                            skips = skips.copy(invalidWorkouts = skips.invalidWorkouts + 1)
                            null
                        }

                        workout.startedAt in starts -> {
                            skips = skips.copy(duplicateWorkouts = skips.duplicateWorkouts + 1)
                            null
                        }

                        else -> planWorkout(workout)?.also { starts += it.startedAt } ?: run {
                            skips = skips.copy(invalidWorkouts = skips.invalidWorkouts + 1)
                            null
                        }
                    }
                }
            return planned.sortedWith(compareBy(PlannedWorkout::finishedAt, PlannedWorkout::startedAt))
        }

        /** [workout] as a session, or null when none of its sets survive. */
        private fun planWorkout(workout: ImportedWorkout): PlannedWorkout? {
            val lines = workout.exercises.mapNotNull(::planLine)
            if (lines.isEmpty()) return null

            val setCount = lines.sumOf(LinePlan::setCount)
            val seconds = workout.durationSeconds?.takeIf { it in 1..MAX_WORKOUT_SECONDS }
                ?: (setCount * ESTIMATED_SECONDS_PER_SET)
            val finishedAt = minOf(workout.startedAt + seconds * MILLIS_PER_SECOND, now)
            val stamp = SetStamp(workout.startedAt, span = finishedAt - workout.startedAt, setCount)
            val grouping = Supersets.tear(lines.map(LinePlan::supersetGroup))

            var before = 0
            return PlannedWorkout(
                startedAt = workout.startedAt,
                finishedAt = finishedAt,
                name = WorkoutSession.normalizeName(workout.name),
                notes = cleanNotes(workout.notes),
                exercises = lines.mapIndexed { index, line ->
                    PlannedWorkoutExercise(
                        exercise = line.ref,
                        notes = line.notes,
                        supersetGroup = grouping[index],
                        sets = PlannedSets(line.source, line.kept, line.type, stamp, before),
                    ).also { before += line.setCount }
                },
                calories = workout.calories?.takeIf { it in CALORIES },
                rating = workout.rating?.takeIf { it in RATINGS },
            )
        }

        /** Which of one exercise's sets survive, or null when none does. */
        private fun planLine(line: ImportedWorkoutExercise): LinePlan? {
            val ref = resolve(line.exercise)
            if (ref == null) {
                skips = skips.copy(invalidSets = skips.invalidSets + line.sets.size)
                return null
            }
            val type = typeOf(line.exercise)
            val valid = BooleanArray(line.sets.size) { index ->
                SetValidator.validate(line.sets[index].toWorkoutSet(type), type).isValid
            }
            val validCount = valid.count { it }
            if (validCount < valid.size) skips = skips.copy(invalidSets = skips.invalidSets + valid.size - validCount)
            if (validCount == 0) return null

            return LinePlan(
                ref = ref,
                notes = cleanNotes(line.notes),
                supersetGroup = line.supersetGroup,
                source = line.sets,
                kept = if (validCount == valid.size) null else keptIndices(valid, validCount),
                type = type,
            )
        }

        /** The indices of [valid] that are true, [count] of them, written straight into the array. */
        private fun keptIndices(
            valid: BooleanArray,
            count: Int,
        ): IntArray {
            val kept = IntArray(count)
            var next = 0
            valid.forEachIndexed { index, isValid -> if (isValid) kept[next++] = index }
            return kept
        }

        /** One exercise of a workout as [planLine] judged it, before the workout numbers its sets. */
        private class LinePlan(
            val ref: ExerciseRef,
            val notes: String?,
            val supersetGroup: Int?,
            val source: List<ImportedSet>,
            val kept: IntArray?,
            val type: ExerciseType,
        ) {
            val setCount: Int get() = kept?.size ?: source.size
        }

        // templates

        private fun planTemplates(): List<PlannedTemplate> {
            val taken = baseline.templates.mapTo(HashSet()) { it.name.trim().lowercase() }
            val existing = baseline.templates.mapTo(
                HashSet(),
            ) { identity(it.name, it.exerciseIds.map(ExerciseRef::Existing)) }
            val planned = mutableListOf<PlannedTemplate>()

            history.templates.forEach { template ->
                val name = cleanName(template.name)
                val lines = template.exercises.mapNotNull { line ->
                    resolve(line.exercise)?.let { ref ->
                        PlannedTemplateExercise(
                            exercise = ref,
                            sets = line.sets.map(::sanitized),
                            notes = cleanNotes(line.notes),
                            supersetGroup = line.supersetGroup,
                        )
                    }
                }
                when {
                    name == null || lines.isEmpty() ->
                        skips = skips.copy(invalidTemplates = skips.invalidTemplates + 1)

                    !existing.add(identity(name, lines.map(PlannedTemplateExercise::exercise))) ->
                        skips = skips.copy(duplicateTemplates = skips.duplicateTemplates + 1)

                    else -> {
                        val unique = uniqueName(name, taken)
                        taken += unique.lowercase()
                        val grouping = Supersets.tear(lines.map(PlannedTemplateExercise::supersetGroup))
                        planned += PlannedTemplate(
                            name = unique,
                            exercises = lines.mapIndexed { index, line -> line.copy(supersetGroup = grouping[index]) },
                        )
                    }
                }
            }
            return planned
        }

        private fun identity(
            name: String,
            exercises: List<ExerciseRef>,
        ): Pair<String, List<ExerciseRef>> = name.trim().lowercase() to exercises

        /** [name], or `name (2)`, `name (3)`... */
        private fun uniqueName(
            name: String,
            taken: Set<String>,
        ): String =
            generateSequence(1) { it + 1 }
                .map { n -> if (n == 1) name else "$name ($n)" }
                .first { it.lowercase() !in taken }

        /** A planned set with every figure outside `SetValidator`'s bounds left unplanned. */
        private fun sanitized(set: PlannedSet): PlannedSet =
            set.copy(
                reps = set.reps?.takeIf { it in SetValidator.REPS_MIN..SetValidator.REPS_MAX },
                weight = set.weight?.takeIf { it in SetValidator.WEIGHT_MIN_MG..SetValidator.WEIGHT_MAX_MG },
                duration = set.duration
                    ?.takeIf { it in SetValidator.DURATION_MIN_SECONDS..SetValidator.DURATION_MAX_SECONDS },
                distance = set.distance?.takeIf { it in SetValidator.DISTANCE_MIN_CM..SetValidator.DISTANCE_MAX_CM },
            )

        // photos

        /**
         * Photos dated inside the import's window, oldest first, without one already on the device or earlier in the
         * file at the same millisecond.
         */
        private fun planPhotos(): List<ImportedPhoto> {
            val times = baseline.photoTimes.toHashSet()
            return history.photos
                .sortedBy(ImportedPhoto::takenAt)
                .filter { photo ->
                    when {
                        photo.takenAt !in 0..now -> {
                            skips = skips.copy(invalidPhotos = skips.invalidPhotos + 1)
                            false
                        }

                        !times.add(photo.takenAt) -> {
                            skips = skips.copy(duplicatePhotos = skips.duplicatePhotos + 1)
                            false
                        }

                        else -> true
                    }
                }
        }

        // measurements

        private fun planMeasurements(): List<BodyMeasurement> {
            val times = baseline.measurementTimes.toHashSet()
            return history.bodyMeasurements
                .sortedBy(BodyMeasurement::createdAt)
                .mapNotNull { source ->
                    val entry = source.copy(id = 0, notes = cleanNotes(source.notes), updatedAt = source.createdAt)
                    when {
                        entry.createdAt !in 0..now || !BodyMeasurementValidator.validate(entry).isValid -> {
                            skips = skips.copy(invalidMeasurements = skips.invalidMeasurements + 1)
                            null
                        }

                        !times.add(entry.createdAt) -> {
                            skips = skips.copy(duplicateMeasurements = skips.duplicateMeasurements + 1)
                            null
                        }

                        else -> entry
                    }
                }
        }
    }

    /** [this] set as the repaired row it is written as, numbered [setNumber] and finished [at]. */
    internal fun ImportedSet.toWorkoutSet(
        type: ExerciseType,
        setNumber: Int = 0,
        at: Long = 0,
    ): WorkoutSet =
        WorkoutSet(
            sessionExerciseId = 0,
            setNumber = setNumber,
            reps = reps.takeIfPositive(),
            weight = weight?.takeIf { it > 0L || (it == 0L && type == ExerciseType.STRENGTH) },
            duration = duration.takeIfPositive(),
            distance = distance.takeIfPositive(),
            heartRateAvg = heartRateAvg?.takeIf { it in HEART_RATES },
            heartRateMax = heartRateMax?.takeIf { it in HEART_RATES },
            elevationGain = elevationGain
                ?.takeIf { type == ExerciseType.ENDURANCE }
                ?.takeIf { it in SetValidator.ELEVATION_GAIN_MIN_CM..SetValidator.ELEVATION_GAIN_MAX_CM },
            steps = steps
                ?.takeIf { type == ExerciseType.ENDURANCE }
                ?.takeIf { it in SetValidator.STEPS_MIN..SetValidator.STEPS_MAX },
            restAfter = restAfter?.takeIf { it in RESTS },
            rpe = rpe?.takeIf { it in WorkoutSet.RPE_MIN..WorkoutSet.RPE_MAX },
            setType = setType,
            completedAt = at,
            isCompleted = true,
            notes = cleanNotes(notes),
            createdAt = at,
            updatedAt = at,
        )

    private val CONTROL_OR_SPACE = Regex("[\\p{Cntrl}\\s]+")

    /** A name as stored: control characters and runs of whitespace collapsed to one space, trimmed. */
    private fun cleanName(raw: String): String? = raw.replace(CONTROL_OR_SPACE, " ").trim().takeIf(String::isNotEmpty)

    /** Free text as stored: trimmed, and blank collapsed to null, as every notes column reads it. */
    private fun cleanNotes(raw: String?): String? = raw?.trim()?.takeIf(String::isNotEmpty)

    private fun Int?.isPositive(): Boolean = this != null && this > 0

    private fun Long?.isPositive(): Boolean = this != null && this > 0L

    private fun Int?.takeIfPositive(): Int? = this?.takeIf { it > 0 }

    private fun Long?.takeIfPositive(): Long? = this?.takeIf { it > 0L }
}

/**
 * When a workout's sets finished: spread evenly from [startedAt] across [span] milliseconds, in the order the
 * [setCount] of them were performed, the last at the finish.
 */
internal class SetStamp(
    private val startedAt: Long,
    private val span: Long,
    private val setCount: Int,
) {
    /** When the [performed]th set of the workout, counting from 1, finished. */
    fun at(performed: Int): Long = startedAt + span * performed / setCount
}

/**
 * One planned exercise's sets, built from the parsed sets each time one is read.
 *
 * @property before how many sets of the workout come before these.
 */
internal class PlannedSets(
    private val source: List<ImportedSet>,
    private val kept: IntArray?,
    private val type: ExerciseType,
    private val stamp: SetStamp,
    private val before: Int,
) : AbstractList<WorkoutSet>(),
    RandomAccess {

    override val size: Int get() = kept?.size ?: source.size

    override fun get(index: Int): WorkoutSet {
        if (index !in 0 until size) throw IndexOutOfBoundsException("index $index, size $size")
        val set = source[kept?.get(index) ?: index]
        return with(ImportPlanner) { set.toWorkoutSet(type, setNumber = index + 1, at = stamp.at(before + index + 1)) }
    }
}
