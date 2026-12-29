package com.titan.feature.home

import com.titan.core.domain.fake.unused
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.model.PlannedSet
import com.titan.core.domain.model.PrType
import com.titan.core.domain.model.TemplateCategory
import com.titan.core.domain.model.TemplateExercise
import com.titan.core.domain.model.UserProgress
import com.titan.core.domain.model.WorkoutTemplate
import com.titan.core.domain.repository.GamificationRepository
import com.titan.core.domain.repository.PersonalRecordRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map

/** The one progress row: the level, the XP and the streak, as a screen reads them. */
class FakeProgressStore(progress: UserProgress? = null) : GamificationRepository by unused() {

    private val stored = MutableStateFlow(progress)

    override fun observeProgress(): Flow<UserProgress?> = stored.asStateFlow()

    fun setProgress(progress: UserProgress?) {
        stored.value = progress
    }
}

/**
 * The records table, as far as `LatestPersonalRecordUseCase` reads it: a count to watch, and a page to take the newest
 * off.
 */
class FakeRecordStore(records: List<PersonalRecordEntry> = emptyList()) : PersonalRecordRepository by unused() {

    private val stored = MutableStateFlow(records)

    override fun observeRecordCount(): Flow<Int> = stored.map { it.size }

    override suspend fun getRecordsPage(
        type: PrType?,
        offset: Int,
        limit: Int,
    ): List<PersonalRecordEntry> =
        stored.value
            .filter { type == null || it.record.type == type }
            .drop(offset)
            .take(limit)

    fun setRecords(records: List<PersonalRecordEntry>) {
        stored.value = records
    }
}

/** A saved template, with [exerciseCount] rows under it. */
fun template(
    id: Long,
    name: String,
    exerciseCount: Int = 1,
    category: TemplateCategory? = null,
): Pair<WorkoutTemplate, List<TemplateExercise>> =
    WorkoutTemplate(id = id, name = name, category = category) to List(exerciseCount) { position ->
        TemplateExercise(
            id = id * 100 + position,
            templateId = id,
            exerciseId = position + 1L,
            position = position,
            sets = List(3) { PlannedSet() },
        )
    }
