package com.titan.core.data.db.dao

import androidx.paging.PagingSource
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.projection.ExerciseTagNameRow
import com.titan.core.data.db.projection.PersonalRecordEntryRow
import com.titan.core.data.db.projection.RecordTallyRow
import com.titan.core.domain.validation.SetValidator
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonalRecordDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(record: PersonalRecordEntity): Long

    @Update
    suspend fun update(record: PersonalRecordEntity)

    @Query("DELETE FROM personal_record WHERE id = :id")
    suspend fun delete(id: Long)

    /**
     * Deletes every record anchored to a set of a session finished at or after [finishedAt], and
     * returns how many went — see `HistoryImportRepository.forgetRecordsOfSessionsFinishedFrom`
     * for the one caller and why it needs this.
     *
     * Bounded by the session's finish rather than the record's own `achieved_at`, because
     * detection runs per session: a session that started before the cut-off and finished after it
     * is replayed whole, so every record it set has to go, including one from a set ticked off
     * before the cut-off.
     */
    @Query(
        """
        DELETE FROM personal_record WHERE workout_set_id IN (
            SELECT ws.id FROM workout_set ws
            JOIN session_exercise se ON se.id = ws.session_exercise_id
            JOIN workout_session s ON s.id = se.session_id
            WHERE s.is_in_progress = 0 AND s.completed_at >= :finishedAt
        )
        """,
    )
    suspend fun deleteForSessionsFinishedFrom(finishedAt: Long): Int

    /**
     * [deleteForSessionsFinishedFrom], narrowed to the records of [exerciseIds] — see
     * `SessionDeletionRepository.forgetRecords` for the one caller, the delete of a finished
     * session, which derives again only the records of the exercises the session held.
     */
    @Query(
        """
        DELETE FROM personal_record WHERE exercise_id IN (:exerciseIds) AND workout_set_id IN (
            SELECT ws.id FROM workout_set ws
            JOIN session_exercise se ON se.id = ws.session_exercise_id
            JOIN workout_session s ON s.id = se.session_id
            WHERE s.is_in_progress = 0 AND s.completed_at >= :finishedAt
        )
        """,
    )
    suspend fun deleteForExercisesOfSessionsFinishedFrom(
        exerciseIds: List<Long>,
        finishedAt: Long,
    ): Int

    /**
     * Writes [record] under [exerciseId]/[prType], but only if [isBetter] accepts the row
     * [getLatestByTypeOnce] currently returns for that exercise and type — evaluated and
     * acted on inside one transaction, so a second call for the same exercise and type
     * cannot read the same "current" row before this one's insert commits. Returns the new
     * row's id, or **null** if [isBetter] rejected the current one.
     *
     * A suspend one-shot read rather than a `Flow`: a `Flow` has no "now", and reading one
     * inside a transaction would not itself make the read part of it.
     */
    @Transaction
    suspend fun insertIfBetter(
        exerciseId: Long,
        prType: String,
        record: PersonalRecordEntity,
        isBetter: (current: PersonalRecordEntity?) -> Boolean,
    ): Long? {
        val current = getLatestByTypeOnce(exerciseId, prType)
        if (!isBetter(current)) return null
        return insert(record)
    }

    /**
     * How many records have ever been broken, across every exercise and type.
     *
     * `COUNT(*)` over the whole table is the honest figure because rows are only ever inserted
     * — [insertIfBetter] never replaces one — so the table is the history rather than a set of
     * current bests. A one-shot for the post-session cascade, which needs the total including
     * the rows it has just written.
     */
    @Query("SELECT COUNT(*) FROM personal_record")
    suspend fun count(): Int

    /**
     * How many records were broken over the half-open millisecond range
     * `[startEpochMillis, endEpochMillisExclusive)`, and across how many exercises.
     *
     * The stats hub's `PRs HIT` tile. In **milliseconds** rather than epoch days, unlike the
     * aggregates on [com.titan.core.data.db.dao.WorkoutSetDao], because `achieved_at` is what
     * this table indexes and translating a day range once at the repository is cheaper than
     * dividing every row by 86,400,000 and losing the index to do it.
     *
     * Counted by when the record was **achieved**, which is the set's own timestamp rather than
     * the session's — the same instant the record was written against, so a period's PR count
     * belongs to the period the lift happened in. That is a hair's breadth from
     * `WorkoutSetDao.getVolumeByWeek`'s rule (the day the *session* was closed out) and they
     * can disagree only for a workout that ran across midnight on the period's boundary.
     * Living with that is better than joining three tables to re-derive a session id the record
     * does not carry.
     *
     * A `Flow`, not a `suspend` one-shot like [count]: this one is read by a screen that has to
     * repaint when the cascade writes a record behind it, where [count] is read *by* the
     * cascade and needs its own writes in the same breath.
     */
    @Query(
        """
        SELECT
            COUNT(*) AS record_count,
            COUNT(DISTINCT exercise_id) AS exercise_count
        FROM personal_record
        WHERE achieved_at >= :startEpochMillis AND achieved_at < :endEpochMillisExclusive
        """,
    )
    fun getRecordTally(
        startEpochMillis: Long,
        endEpochMillisExclusive: Long,
    ): Flow<RecordTallyRow>

    @Query("SELECT * FROM personal_record WHERE exercise_id = :exerciseId ORDER BY achieved_at DESC")
    fun getByExercise(exerciseId: Long): Flow<List<PersonalRecordEntity>>

    /**
     * Paginated variant of [getByExercise]. Records accumulate over time, so the
     * per-exercise records screen can page through the history while [getByExercise]
     * stays available for callers that need the whole set at once.
     */
    @Query("SELECT * FROM personal_record WHERE exercise_id = :exerciseId ORDER BY achieved_at DESC")
    fun getByExercisePaginated(exerciseId: Long): PagingSource<Int, PersonalRecordEntity>

    @Query(
        """
        SELECT * FROM personal_record
        WHERE exercise_id = :exerciseId AND pr_type = :prType
        ORDER BY achieved_at DESC
        LIMIT 1
        """,
    )
    suspend fun getLatestByTypeOnce(
        exerciseId: Long,
        prType: String,
    ): PersonalRecordEntity?

    /**
     * The [limit] most recently achieved records across every exercise, for the
     * "recent PRs" summary on the home and session-summary screens. Bounded by
     * `LIMIT`, and served by the `achieved_at` index rather than sorting the
     * whole table.
     */
    @Query("SELECT * FROM personal_record ORDER BY achieved_at DESC LIMIT :limit")
    fun getRecentRecords(limit: Int): Flow<List<PersonalRecordEntity>>

    /**
     * One window of every record, newest first, with what each one beat and where it was set.
     *
     * ### The page is cut first, and everything else is done to the rows that survive
     *
     * The shape is load-bearing, in the way `getHeadlineRecords` is — see PERSISTENCE.md, *An
     * index is not always the whole story*. The innermost `SELECT` filters, orders and applies
     * `LIMIT`/`OFFSET` against `personal_record` alone; only then are the three joins and the
     * improvement lookup run, over at most [limit] rows. Written the other way round — a window
     * function over the whole table, paged on the outside — every page reads and sorts the entire
     * history to return twenty rows, so the cost of scrolling grows with how long the user has
     * been training. That is what #103 rules out, and `LargeHistoryBenchmarkTest` is what holds
     * it. Against its 10,000-record stress fixture the window-function shape measures 22-28ms a
     * page and this one 1-5ms; the gap is not the point, though, since only one of the two stays
     * where it is as the table grows. Treat the shape as load-bearing and re-measure rather than
     * reason about it if you rewrite it.
     *
     * SQLite will not flatten a subquery that carries a `LIMIT` into an outer query that is a
     * join, so the derived table is guaranteed to be cut to size before the joins see it. The
     * joins being `LEFT` is what makes that safe to say: an `INNER` one could drop rows *after*
     * the window was taken, returning a short page that Paging would read as the end of the list.
     *
     * ### The improvement is one indexed lookup per returned row
     *
     * `previous_value` is the nearest earlier record of the same exercise *and* kind — the figure
     * this record replaced. A correlated subquery ordered `achieved_at DESC, id DESC LIMIT 1`,
     * served by the `(exercise_id, achieved_at)` index, so it is a seek within one exercise's
     * history rather than a scan of the table. The `id` tiebreak is not decoration: several kinds
     * are written off the same set and therefore share an `achieved_at` to the millisecond, so
     * ordering on the timestamp alone would leave which record came first undefined.
     *
     * It looks at the whole table rather than at the filtered page, so a filtered list still
     * knows what each record beat — the property the old `LAG` got by partitioning before
     * filtering.
     *
     * The value being compared is chosen by kind, because each kind lives in its own column,
     * `MAX_VOLUME` and `MAX_WEIGHTED_HOLD` live in `weight`, and `BEST_PACE` lives in no column at
     * all: it is the previous record's own duration over its own distance, in whole nanoseconds
     * per centimetre — the figure the engine ranks paces on — so a 10 km run is measured against
     * the 5 km it beat by pace rather than by total time, which would read a faster but longer run
     * as a slower one. Integer arithmetic throughout, rounded half up by adding half the divisor
     * before SQLite's integer division, exactly as `paceOf` rounds in Kotlin. A duration or a
     * distance outside `SetValidator`'s bounds gives no figure, as `paceOf` gives none: inside
     * them `duration` is at most 864,000 s, so the product stays far inside a 64-bit integer,
     * where a restored row past them would push SQLite into floating point. See
     * `PersonalRecord.rankedFigure`, which makes the same choice for the row that is drawn. The
     * two agree by inspection rather than by construction, which is a seam worth knowing about: a
     * ninth kind has to be added in both.
     *
     * ### Ordering, filtering and the index
     *
     * `achieved_at DESC, id DESC` so the `achieved_at` index serves the sort — `id` is the rowid,
     * which every SQLite index carries as its implicit final column, so the tiebreak comes free
     * rather than costing a sort. The type filter is `:type IS NULL OR pr_type = :type`, so "all"
     * and "one kind" are one query rather than two that could drift apart. A filtered page cannot
     * seek — the disjunction is not sargable — but it still walks the index in order and stops
     * once it has `limit + offset` matches, rather than sorting the table.
     *
     * ### Why the joins are `LEFT`
     *
     * An exercise deleted from the catalogue, or a set whose session row is gone, must not delete
     * the user's record from their own history. Both joins therefore keep the record and leave the
     * name null or the badge false.
     *
     * ### Which session is the recent one
     *
     * The last session finished in the app, not the last one finished anywhere: a session
     * imported from Health Connect has no sets, so it can hold no record, and one that finished
     * after the last workout logged here would otherwise take the badge from every record that
     * workout set.
     *
     * @param type the kind to list, or null for all of them.
     * @param limit how many rows to return.
     * @param offset how many to skip.
     */
    @Query(
        """
        SELECT
            record.id AS id,
            record.exercise_id AS exercise_id,
            record.workout_set_id AS workout_set_id,
            record.pr_type AS pr_type,
            record.weight AS weight,
            record.reps AS reps,
            record.distance AS distance,
            record.duration AS duration,
            record.estimated_1rm AS estimated_1rm,
            record.achieved_at AS achieved_at,
            (
                SELECT
                    CASE previous.pr_type
                        WHEN 'MAX_WEIGHT' THEN previous.weight
                        WHEN 'MAX_VOLUME' THEN previous.weight
                        WHEN 'MAX_REPS' THEN previous.reps
                        WHEN 'ESTIMATED_1RM' THEN previous.estimated_1rm
                        WHEN 'MAX_WEIGHTED_HOLD' THEN previous.weight
                        WHEN 'MAX_DISTANCE' THEN previous.distance
                        WHEN 'MAX_DURATION' THEN previous.duration
                        WHEN 'BEST_PACE' THEN CASE
                            WHEN previous.duration BETWEEN 1 AND ${SetValidator.DURATION_MAX_SECONDS}
                                AND previous.distance BETWEEN 1 AND ${SetValidator.DISTANCE_MAX_CM}
                            THEN (previous.duration * 1000000000 + previous.distance / 2) / previous.distance
                        END
                    END
                FROM personal_record AS previous
                WHERE previous.exercise_id = record.exercise_id
                    AND previous.pr_type = record.pr_type
                    AND previous.achieved_at <= record.achieved_at
                    AND (
                        previous.achieved_at < record.achieved_at
                        OR previous.id < record.id
                    )
                ORDER BY previous.achieved_at DESC, previous.id DESC
                LIMIT 1
            ) AS previous_value,
            exercise.name AS exercise_name,
            CASE
                WHEN session_exercise.session_id IS NOT NULL
                    AND session_exercise.session_id = (
                        SELECT id FROM workout_session
                        WHERE is_in_progress = 0 AND completed_at IS NOT NULL AND health_connect_id IS NULL
                        ORDER BY completed_at DESC
                        LIMIT 1
                    )
                THEN 1 ELSE 0
            END AS is_recent
        FROM (
            SELECT * FROM personal_record
            WHERE :type IS NULL OR pr_type = :type
            ORDER BY achieved_at DESC, id DESC
            LIMIT :limit OFFSET :offset
        ) AS record
        LEFT JOIN exercise ON exercise.id = record.exercise_id
        LEFT JOIN workout_set ON workout_set.id = record.workout_set_id
        LEFT JOIN session_exercise ON session_exercise.id = workout_set.session_exercise_id
        ORDER BY record.achieved_at DESC, record.id DESC
        """,
    )
    suspend fun getRecordsPage(
        type: String?,
        limit: Int,
        offset: Int,
    ): List<PersonalRecordEntryRow>

    /**
     * How many records exist, re-emitted whenever the table changes.
     *
     * The invalidation signal for the list's own `PagingSource`, which — unlike Room's — is not
     * told when the table moves under it. See `PersonalRecordRepository.observeRecordCount`.
     */
    @Query("SELECT COUNT(*) FROM personal_record")
    fun observeCount(): Flow<Int>

    /**
     * One record per exercise — the one worth putting on a list row.
     *
     * A row has space for a single figure and an exercise accumulates records of several
     * kinds off the same sets, so something has to choose. The order — [HEADLINE_RANK] — is
     * what a lifter would quote: what you lifted, then what you lifted it for, then how far, how fast and
     * how long — a hold's longest time before the load it was held with, which is the record
     * a plank is known by — and only then the two derived figures — an estimated 1RM is
     * arithmetic over a set that already has a `MAX_WEIGHT` record, and a volume record is a
     * property of a session rather than of a lift. The exercise's type decides which kinds it
     * can have at all (see `PrType.eligibleFor`), so a run is headlined by its distance and a
     * plank by its time without this having to know which is which.
     *
     * Ties inside a kind go to the most recent, which is also the best: a record of a given
     * kind is only written when it beats the one before it.
     *
     * ### Why the query is shaped the way it is
     *
     * The obvious spelling — `WHERE best.id = (SELECT … WHERE candidate.exercise_id =
     * best.exercise_id …)` — is correlated on the *outer row*, so SQLite runs it once per
     * record rather than once per exercise, and the `ORDER BY` cannot use the
     * `(exercise_id, achieved_at)` index because its leading key is an expression, so each
     * evaluation builds a temporary b-tree. That measured **1,263 ms** against
     * `LargeHistoryBenchmarkTest`'s 10,000-record fixture, over a 500 ms budget.
     *
     * Driving it from `SELECT DISTINCT exercise_id` instead pins the subquery to one
     * evaluation per exercise that has any record at all — a few hundred on a real device —
     * and turns the outer half into an id lookup. Same rows, same order of preference.
     * `LargeHistoryBenchmarkTest` holds it to the budget, so this shape is load-bearing.
     */
    @Query(
        """
        SELECT * FROM personal_record
        WHERE id IN (
            SELECT (
                SELECT candidate.id FROM personal_record candidate
                WHERE candidate.exercise_id = present.exercise_id
                ORDER BY $HEADLINE_RANK ASC, candidate.achieved_at DESC
                LIMIT 1
            )
            FROM (SELECT DISTINCT exercise_id FROM personal_record) present
        )
        """,
    )
    fun getHeadlineRecords(): Flow<List<PersonalRecordEntity>>

    /**
     * Every record [sessionId]'s sets earned, in the order the session performed its exercises
     * and, within one exercise, in [getHeadlineRecords]'s order of preference.
     *
     * The session recap's read. A record points at the set it was read off, so the records a
     * session set are the ones whose set belongs to it — a join rather than a window on
     * `achieved_at`, so nothing depends on two sessions never overlapping in time. Every kind and
     * not only the headline one: a second 5 km that ties the first on distance but beats it on
     * pace has set a record, and the headline for that exercise is still the first one's
     * distance.
     *
     * Served by the `session_id`, `session_exercise_id` and `workout_set_id` indexes, so the cost
     * is the session's own sets and nothing else's. `INNER` joins, because a record whose set
     * belongs to no session belongs to no session's recap either.
     */
    @Query(
        """
        SELECT personal_record.* FROM personal_record
        INNER JOIN workout_set ON workout_set.id = personal_record.workout_set_id
        INNER JOIN session_exercise ON session_exercise.id = workout_set.session_exercise_id
        WHERE session_exercise.session_id = :sessionId
        ORDER BY session_exercise.position ASC, $HEADLINE_RANK ASC, personal_record.id ASC
        """,
    )
    fun getBySession(sessionId: Long): Flow<List<PersonalRecordEntity>>

    /**
     * The id of every session that set at least one record, of any kind, ever.
     *
     * The session list's badge. Every record rather than the current bests, because a session
     * that set a record still set it after a later one beat it — the badge says what happened in
     * that workout, not what stands today. One read for the whole list rather than one per row,
     * and a few hundred ids at most on a long history.
     */
    @Query(
        """
        SELECT DISTINCT session_exercise.session_id FROM personal_record
        INNER JOIN workout_set ON workout_set.id = personal_record.workout_set_id
        INNER JOIN session_exercise ON session_exercise.id = workout_set.session_exercise_id
        """,
    )
    fun observeSessionIdsWithRecords(): Flow<List<Long>>

    /**
     * Every exercise carrying one of [tagNames], one row per exercise and tag.
     *
     * How a record learns whether its exercise reads a pace as a speed or per hundred metres —
     * see `PaceStyle` — without each records query joining two more tables onto rows that are
     * mostly lifts. The answer is a handful of rows (the seed tags a few cardio movements, and
     * nothing else), so the repository reads it whole and looks records up in it. The `EXISTS`
     * shape the warm-up query uses would be the alternative, and it would put the same join on
     * the hot paths `LargeHistoryBenchmarkTest` measures.
     *
     * A `Flow`, re-emitted when either table changes, so a user who tags their own exercise sees
     * its records re-read without the records table having moved.
     */
    @Query(EXERCISE_TAGS_QUERY)
    fun observeExerciseTags(tagNames: List<String>): Flow<List<ExerciseTagNameRow>>

    /** [observeExerciseTags], once — for the paged read, which is a one-shot itself. */
    @Query(EXERCISE_TAGS_QUERY)
    suspend fun getExerciseTags(tagNames: List<String>): List<ExerciseTagNameRow>
}

/**
 * The read behind [PersonalRecordDao.observeExerciseTags] and [PersonalRecordDao.getExerciseTags]:
 * one statement for the observed and the one-shot form, so the two cannot drift apart.
 */
private const val EXERCISE_TAGS_QUERY = """
    SELECT et.exercise_id AS exercise_id, t.name AS tag_name
    FROM exercise_tag et
    INNER JOIN tag t ON t.id = et.tag_id
    WHERE t.name IN (:tagNames)
"""

/**
 * Which of an exercise's records is the one worth headlining, as a sort key — lower first. See
 * [PersonalRecordDao.getHeadlineRecords] for the reasoning behind the order.
 *
 * One expression for every query that ranks records this way, so the headline a list row shows
 * and the record a session recap leads with cannot disagree. `pr_type` is unqualified so the
 * expression reads whichever `personal_record` the query sorts: every query using it has exactly
 * one in its innermost scope. The names are spelled out because that is what the column holds —
 * the persisted form of `PrType`, pinned by the domain's `PersistedEnumTest`.
 */
private const val HEADLINE_RANK = """
    CASE pr_type
        WHEN 'MAX_WEIGHT' THEN 0
        WHEN 'MAX_REPS' THEN 1
        WHEN 'MAX_DISTANCE' THEN 2
        WHEN 'BEST_PACE' THEN 3
        WHEN 'MAX_DURATION' THEN 4
        WHEN 'MAX_WEIGHTED_HOLD' THEN 5
        WHEN 'ESTIMATED_1RM' THEN 6
        WHEN 'MAX_VOLUME' THEN 7
        ELSE 8
    END
"""
