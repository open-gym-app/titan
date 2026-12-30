package com.titan.core.data.repository

import com.titan.core.data.db.dao.PersonalRecordDao
import com.titan.core.data.db.entity.PersonalRecordEntity
import com.titan.core.data.db.observeInChunks
import com.titan.core.data.db.projection.ExerciseTagNameRow
import com.titan.core.data.db.projection.PersonalRecordColumns
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.domain.model.PaceStyle
import com.titan.core.domain.model.PersonalRecord
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.RecordTally
import com.titan.core.domain.repository.PersonalRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import javax.inject.Inject

/**
 * The records, over [PersonalRecordDao]. Every record is returned with its exercise's [PaceStyle], read from its tags
 * and joined in memory.
 */
class PersonalRecordRepositoryImpl @Inject constructor(
    private val personalRecordDao: PersonalRecordDao,
    private val personalRecordMapper: PersonalRecordMapper,
) : PersonalRecordRepository {

    override fun getHeadlineRecords(): Flow<Map<Long, PersonalRecord>> =
        combine(personalRecordDao.getHeadlineRecords(), observePaceStyles()) { rows, styles ->
            rows.mapNotNull { toDomainOrNull(it, styles) }.associateBy { it.exerciseId }
        }

    /** Newest first. Unreadable rows are dropped. */
    override fun getRecordsForExercise(exerciseId: Long): Flow<List<PersonalRecord>> =
        combine(personalRecordDao.getByExercise(exerciseId), observePaceStyles()) { rows, styles ->
            rows.mapNotNull { toDomainOrNull(it, styles) }
        }

    override fun getRecordsForSession(sessionId: Long): Flow<List<PersonalRecord>> =
        combine(personalRecordDao.getBySession(sessionId), observePaceStyles()) { rows, styles ->
            rows.mapNotNull { toDomainOrNull(it, styles) }
        }

    override fun observeSessionsWithRecords(sessionIds: Collection<Long>): Flow<Set<Long>> =
        sessionIds.observeInChunks(personalRecordDao::observeSessionIdsWithRecords).map(List<Long>::toSet)

    /** Counts rows this build can't read too. */
    override suspend fun count(atMost: Int): Int = personalRecordDao.count(atMost)

    /** One window of the list. Unreadable rows are dropped. */
    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> {
        val rows = personalRecordDao.getRecordsPage(type = type?.name, limit = limit, offset = offset)
        if (rows.isEmpty()) return emptyList()
        val styles = personalRecordDao.getExerciseTags(PaceStyle.TAG_NAMES).toPaceStyles()
        return rows.mapNotNull { row ->
            val record = toDomainOrNull(row.record.toEntity(), styles) ?: return@mapNotNull null
            PersonalRecordEntry(
                record = record,
                exerciseName = row.exerciseName,
                previousValue = row.previousValue,
                isRecent = row.isRecent,
            )
        }
    }

    override fun observeRecordCount(): Flow<Int> =
        combine(
            personalRecordDao.observeCount(),
            personalRecordDao.observeLastFinishedSessionId().distinctUntilChanged(),
            personalRecordDao.observeRecordedExerciseNames().distinctUntilChanged(),
            observePaceStyles().distinctUntilChanged(),
        ) { count, _, _, _ -> count }

    /** Counts rows this build can't read too. Inclusive UTC days in, a half-open millisecond range out. */
    override fun getRecordTally(days: ClosedRange<LocalDate>): Flow<RecordTally> =
        personalRecordDao.getRecordTally(
            startEpochMillis = days.start.toEpochDay() * MILLIS_PER_DAY,
            endEpochMillisExclusive = (days.endInclusive.toEpochDay() + 1) * MILLIS_PER_DAY,
        ).map { row -> RecordTally(records = row.recordCount, exercises = row.exerciseCount) }

    override suspend fun insertIfBetter(
        exerciseId: Long,
        type: PrType,
        record: PersonalRecord,
        isBetter: (current: PersonalRecord?) -> Boolean,
    ): PersonalRecord? {
        val id = personalRecordDao.insertIfBetter(
            exerciseId = exerciseId,
            prType = type.name,
            record = personalRecordMapper.toEntity(record),
        ) { current -> isBetter(current?.let(personalRecordMapper::toDomainOrNull)) }
        return id?.let { record.copy(id = it) }
    }

    override suspend fun insertEachIfBetter(
        candidates: List<PersonalRecord>,
        isBetter: (candidate: PersonalRecord, current: PersonalRecord?) -> Boolean,
    ) = personalRecordDao.insertEachIfBetter(candidates.map(personalRecordMapper::toEntity)) { candidate, current ->
        isBetter(
            checkNotNull(personalRecordMapper.toDomainOrNull(candidate)),
            current?.let(personalRecordMapper::toDomainOrNull),
        )
    }

    /** Each tagged exercise's style, re-emitted when anyone tags or untags one. */
    private fun observePaceStyles(): Flow<Map<Long, PaceStyle>> =
        personalRecordDao.observeExerciseTags(PaceStyle.TAG_NAMES).map { it.toPaceStyles() }

    private fun toDomainOrNull(
        entity: PersonalRecordEntity,
        styles: Map<Long, PaceStyle>,
    ): PersonalRecord? =
        personalRecordMapper.toDomainOrNull(entity)?.let { record ->
            styles[record.exerciseId]?.let { record.copy(paceStyle = it) } ?: record
        }
}

/** Folds the tag rows into one style per exercise. Untagged exercises are absent. */
private fun List<ExerciseTagNameRow>.toPaceStyles(): Map<Long, PaceStyle> =
    groupBy(ExerciseTagNameRow::exerciseId) { it.tagName }.mapValues { (_, names) -> PaceStyle.of(names) }

private const val MILLIS_PER_DAY = 86_400_000L

private fun PersonalRecordColumns.toEntity() =
    PersonalRecordEntity(
        id = id,
        exerciseId = exerciseId,
        workoutSetId = workoutSetId,
        prType = prType,
        weight = weight,
        reps = reps,
        distance = distance,
        duration = duration,
        estimated1Rm = estimated1Rm,
        achievedAt = achievedAt,
    )
