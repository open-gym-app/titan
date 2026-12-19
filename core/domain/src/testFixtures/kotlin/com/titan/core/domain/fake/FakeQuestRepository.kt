package com.titan.core.domain.fake

import com.titan.core.domain.repository.QuestRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate

/** The quest completions, in memory, keyed the way the table is. */
class FakeQuestRepository : QuestRepository {

    private val completions = MutableStateFlow<Map<Key, Instant>>(emptyMap())

    /** Every completion written, in call order, for asserting what a pass actually banked. */
    val written = mutableListOf<Key>()

    /** When set, the next [completeQuest] throws it. */
    var failNext: Throwable? = null

    /** When set, [completeQuest] throws once this many rows are on file. */
    var refuseWriteAfter: Int? = null

    override fun observeCompletedIds(periodStart: LocalDate): Flow<Set<String>> =
        completions.map { rows ->
            rows.keys.filter { it.periodStart == periodStart }.map(Key::questId).toSet()
        }

    override suspend fun completeQuest(
        questId: String,
        periodStart: LocalDate,
        completedAt: Instant,
    ): Boolean {
        failNext?.let {
            failNext = null
            throw it
        }
        val key = Key(questId, periodStart)
        if (key in completions.value) return false
        if (written.size == refuseWriteAfter) error("the quest table is not writable")
        completions.value = completions.value + (key to completedAt)
        written += key
        return true
    }

    /** Marks [questId] as already completed in [periodStart]'s period, without going through a pass. */
    fun seedCompleted(
        questId: String,
        periodStart: LocalDate,
        completedAt: Instant = Instant.EPOCH,
    ) {
        completions.value = completions.value + (Key(questId, periodStart) to completedAt)
    }

    /** When [questId] was completed in [periodStart]'s period, or null if it was not. */
    fun completedAt(
        questId: String,
        periodStart: LocalDate,
    ): Instant? = completions.value[Key(questId, periodStart)]

    /** The pair a completion is identified by. */
    data class Key(
        val questId: String,
        val periodStart: LocalDate,
    )
}

/** What has been banked this period, as a flow a test writes to. */
class FakeQuestCompletions : QuestRepository by unused() {

    val completed = MutableStateFlow(emptySet<String>())

    override fun observeCompletedIds(periodStart: LocalDate): Flow<Set<String>> = completed
}
