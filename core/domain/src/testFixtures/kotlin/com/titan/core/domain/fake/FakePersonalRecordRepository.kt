package com.titan.core.domain.fake

import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.model.best
import com.titan.core.domain.model.rankedFigure
import com.titan.core.domain.repository.PersonalRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import java.time.LocalDate

/** The records table, in memory. */
class FakePersonalRecordRepository(records: List<PersonalRecord> = emptyList()) :
    PersonalRecordRepository by unused() {

    private val records = MutableStateFlow(records)
    private val names = mutableMapOf<Long, String>()

    /** The kinds, the one preferred as the headline first. */
    private val headlineOrder = listOf(
        PrType.MAX_WEIGHT,
        PrType.MAX_REPS,
        PrType.MAX_DISTANCE,
        PrType.BEST_PACE,
        PrType.MAX_DURATION,
        PrType.MAX_WEIGHTED_HOLD,
        PrType.ESTIMATED_1RM,
        PrType.MAX_VOLUME,
    )
    private var nextId = (records.maxOfOrNull(PersonalRecord::id) ?: 0L) + 1L

    /** Records achieved at or after this count as recent — the `NEW` badge's condition. */
    var recentSince: Long? = null

    /** Every row written, oldest first, for assertions a `Flow` read would be clumsy for. */
    val inserted: List<PersonalRecord> get() = records.value

    /** Thrown by [insertIfBetter]. */
    var insertFailure: Throwable? = null

    /** Throw from the write once this many rows are on file, or never when null. */
    var refuseWriteAfter: Int? = null

    override suspend fun count(atMost: Int): Int = records.value.size.coerceAtMost(atMost)

    /** Drops every record [predicate] matches and says how many went. */
    fun forget(predicate: (PersonalRecord) -> Boolean): Int {
        val gone = records.value.count(predicate)
        records.value = records.value.filterNot(predicate)
        return gone
    }

    /** Swaps every row for [rows] in one write. */
    fun replaceAll(rows: List<PersonalRecord>) {
        records.value = rows
    }

    /** Puts back a row [forget] took, as it was, id included. */
    fun restore(record: PersonalRecord) {
        records.value += record
    }

    /** Puts [record] on file without going through [insertIfBetter], for a test that wants a history. */
    fun seed(record: PersonalRecord) {
        records.value += record.copy(id = nextId++)
    }

    /** The period's tally, derived from what has been written. */
    override fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally> {
        val start = days.start.toEpochDay() * MILLIS_PER_DAY
        val end = (days.endInclusive.toEpochDay() + 1) * MILLIS_PER_DAY
        return records.map { rows ->
            val inPeriod = rows.filter { it.achievedAt in start until end }
            RecordTally(
                records = inPeriod.size,
                exercises = inPeriod.distinctBy(PersonalRecord::exerciseId).size,
            )
        }
    }

    /** The exercise's records newest first. */
    override fun getRecordsForExercise(exerciseId: Long): Flow<List<PersonalRecord>> =
        records.map { rows ->
            rows.filter { it.exerciseId == exerciseId }
                .sortedByDescending(PersonalRecord::achievedAt)
        }

    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> =
        records.map { rows ->
            rows.groupBy(PersonalRecord::exerciseId).mapValues { (_, group) ->
                checkNotNull(headlineOrder.firstNotNullOfOrNull { type -> group.filter { it.type == type }.best() })
            }
        }

    override suspend fun insertIfBetter(
        exerciseId: Long,
        type: PrType,
        record: PersonalRecord,
        isBetter: (current: PersonalRecord?) -> Boolean,
    ): PersonalRecord? {
        insertFailure?.let { throw it }
        val current = records.value
            .filter { it.exerciseId == exerciseId && it.type == type }
            .best()
        if (!isBetter(current)) return null
        if (records.value.size == refuseWriteAfter) error("the records table is not writable")
        val stored = record.copy(id = nextId++)
        records.value += stored
        return stored
    }

    override suspend fun insertEachIfBetter(
        candidates: List<PersonalRecord>,
        isBetter: (candidate: PersonalRecord, current: PersonalRecord?) -> Boolean,
    ) = candidates.forEach { candidate ->
        insertIfBetter(candidate.exerciseId, candidate.type, candidate) { current -> isBetter(candidate, current) }
    }

    /** One window of the records list: every record newest first, the best before it and the name it was set on. */
    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> =
        records.value
            .filter { type == null || it.type == type }
            .sortedWith(oldestFirst.reversed())
            .drop(offset)
            .take(limit)
            .map { record ->
                PersonalRecordEntry(
                    record = record,
                    exerciseName = names[record.exerciseId],
                    previousValue = previousValueOf(record),
                    isRecent = recentSince?.let { record.achievedAt >= it } == true,
                )
            }

    override fun observeRecordCount(): Flow<Int> = records.map { it.size }

    /** What [exerciseId] is called, for the rows a list joins the catalogue onto. */
    fun nameExercise(
        exerciseId: Long,
        name: String,
    ) {
        names[exerciseId] = name
    }

    /**
     * The best figure before [record]: the best earlier row of its exercise and type, read through the same [rankedFigure] the
     * engine compares on.
     */
    private fun previousValueOf(record: PersonalRecord): Long? =
        records.value
            .filter {
                it.exerciseId == record.exerciseId &&
                    it.type == record.type &&
                    oldestFirst.compare(it, record) < 0
            }
            .best()
            ?.rankedFigure
}

/** By date, then by id for records of the same date. */
private val oldestFirst = compareBy(PersonalRecord::achievedAt, PersonalRecord::id)

/** What a day is, in the milliseconds a record's `achievedAt` is stored in. */
private const val MILLIS_PER_DAY = 86_400_000L

/** The record tally alone, as a flow a test writes to. */
class FakeRecordTally : PersonalRecordRepository by unused() {

    val tally = MutableStateFlow(RecordTally(records = 0, exercises = 0))

    /** Every range the tally was read over, in call order. */
    val requestedRanges = mutableListOf<ClosedRange<LocalDate>>()

    override fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally> {
        requestedRanges += days
        return tally
    }

    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> = flowOf(emptyMap())
}
