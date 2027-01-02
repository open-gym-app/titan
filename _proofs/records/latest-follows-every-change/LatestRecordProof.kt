// proof:target core/data
package com.titan.core.data.db

import androidx.room.withTransaction
import com.titan.core.data.mapper.PersonalRecordMapper
import com.titan.core.data.repository.PersonalRecordRepositoryImpl
import com.titan.core.domain.model.PersonalRecordEntry
import com.titan.core.domain.usecase.LatestPersonalRecordUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Test
import kotlin.random.Random

/** `records/latest-follows-every-change` over random transactions. */
class LatestRecordProof : RoomTestBase() {

    @Test
    fun `the last value emitted is the newest record on file`() =
        runBlocking(Dispatchers.Default) {
            val bench = db.exerciseDao().insert(exercise())
            val row = db.sessionExerciseDao().insert(sessionExercise(db.workoutSessionDao().insert(session()), bench, 0))
            val set = db.workoutSetDao().insert(workoutSet(row, 1))
            val dao = db.personalRecordDao()
            val repository = PersonalRecordRepositoryImpl(dao, PersonalRecordMapper())
            val seen = MutableStateFlow<PersonalRecordEntry?>(null)
            val collection = launch { LatestPersonalRecordUseCase(repository)().collect { seen.value = it } }
            val random = Random(1)

            repeat(TRANSACTIONS) { step ->
                db.withTransaction {
                    val replaces = step % 3 != 0
                    if (replaces || step % 9 == 0) db.openHelper.writableDatabase.execSQL("DELETE FROM personal_record")
                    if (step % 9 != 0) {
                        dao.insert(personalRecord(bench, set, achievedAt = random.nextLong(1_000_000)).copy(weight = step + 1L))
                    }
                }
                val newest = repository.getRecordsPage(type = null, offset = 0, limit = 1).firstOrNull()
                withTimeout(5_000) { seen.first { it == newest } }
            }
            collection.cancel()
        }

    private companion object {
        const val TRANSACTIONS = 300
    }
}
