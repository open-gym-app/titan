// proof:target core/data
package com.titan.core.data.db

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.titan.core.data.db.entity.PetEntity
import com.titan.core.data.repository.RoomTransactionRunner
import com.titan.core.domain.fake.FakeUserPreferencesRepository
import com.titan.core.domain.gamification.FoodDrop
import com.titan.core.domain.gamification.XpCalculator
import com.titan.core.domain.model.SessionProgression
import com.titan.core.domain.model.XpEvent
import com.titan.core.domain.model.XpGrant
import com.titan.core.domain.random.RandomSource
import com.titan.core.domain.time.Clock
import com.titan.core.domain.usecase.AwardXpUseCase
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.Instant
import kotlin.random.Random

/** `sessions/cascade-survives-a-failed-step` over random histories, with each table refusing writes in turn. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], manifest = Config.NONE)
class CascadeProof {

    @Test
    fun `one transaction leaves the store and the progression the steps leave on their own`() {
        val failedSteps = mutableSetOf<String>()
        val refusals = REFUSALS.flatMap { listOf(it to "ABORT", it to "ROLLBACK") }
        (listOf(null) + refusals).forEachIndexed { seed, refusal ->
            val together = finishAll(seed, refusal, inOneTransaction = true)
            val apart = finishAll(seed, refusal, inOneTransaction = false)

            assertEquals("progressions with $refusal", apart.first, together.first)
            apart.second.forEach { (table, rows) ->
                assertEquals("$table with $refusal", rows, together.second[table])
            }
            failedSteps += apart.first.flatMap { it.second }
        }
        assertTrue("only $failedSteps failed", failedSteps.size >= 7)
    }

    @Test
    fun `awards banked in one write are those banked one by one`() {
        val random = Random(5)
        repeat(60) { round ->
            val start = if (round % 5 == 0) XpCalculator.MAX_TOTAL_XP - 400 else random.nextLong(5_000)
            val limit = if (round % 2 == 0) null else start + random.nextLong(600)
            val events = List(random.nextInt(12)) {
                if (random.nextInt(4) == 0) XpEvent.SessionFinished else XpEvent.SetLogged
            }
            val together = bank(start, limit) { award, into -> award.each(events, into, inTransaction = false) }
            val apart = bank(start, limit) { award, into -> events.forEach { into += XpGrant(it, award(it)) } }

            assertEquals("$events from $start to $limit", apart, together)
        }
    }

    private fun bank(
        start: Long,
        limit: Long?,
        banked: suspend (AwardXpUseCase, MutableList<XpGrant>) -> Unit,
    ): Triple<List<XpGrant>, Boolean, List<List<String?>>> =
        withDatabase { db ->
            val gamification = stack(db, inOneTransaction = false).gamification
            gamification.addXp(0, XpCalculator::levelForTotalXp)
            val sql = db.openHelper.writableDatabase
            sql.execSQL("UPDATE user_progress SET total_xp = $start")
            if (limit != null) refuse(db, "UPDATE ON user_progress", "WHEN NEW.total_xp > $limit")
            val grants = mutableListOf<XpGrant>()
            val refused = runCatching { banked(AwardXpUseCase(gamification), grants) }.isFailure
            Triple(grants, refused, db.rowsOf("SELECT total_xp, current_level FROM user_progress"))
        }

    /** The progression of each session of the history [seed] draws, with its failed steps, and every table after. */
    private fun finishAll(
        seed: Int,
        refusal: Pair<String, String>?,
        inOneTransaction: Boolean,
    ): Pair<List<Pair<SessionProgression, List<String>>>, Map<String, List<List<String?>>>> =
        withDatabase { db ->
            RandomHistory(db, Random(seed)).seed(sessions = 25)
            db.openHelper.writableDatabase.execSQL(
                "INSERT INTO collected_item (id, collectible_id, source, acquired_at) VALUES (1, 'egg', 'SESSION_FINISHED', 0)",
            )
            db.petDao().hatch(PetEntity(speciesId = "iron_cub", hatchedFromItemId = 1, hatchedAt = 0))
            val pipeline = stack(db, inOneTransaction).pipeline
            val finished = db.rowsOf(
                "SELECT id, completed_at FROM workout_session WHERE is_in_progress = 0 AND completed_at IS NOT NULL " +
                    "ORDER BY completed_at, id",
            )
            val progressions = finished.mapIndexed { index, (id, at) ->
                if (index == finished.size / 3 && refusal != null) refuse(db, refusal.first, raise = refusal.second)
                if (index == finished.size * 2 / 3) db.openHelper.writableDatabase.execSQL("DROP TRIGGER IF EXISTS refuse")
                val progression = pipeline(checkNotNull(id).toLong(), Instant.ofEpochMilli(checkNotNull(at).toLong()))
                progression.copy(failures = emptyList()) to progression.failures.map { it.step.name }
            }
            val tables = db.rowsOf(
                "SELECT name FROM sqlite_master WHERE type = 'table' AND name NOT LIKE 'room_%' ORDER BY name",
            ).map { checkNotNull(it.single()) }
            progressions to tables.associateWith { db.rowsOf("SELECT * FROM `$it` ORDER BY rowid") }
        }

    private fun refuse(
        db: TitanDatabase,
        write: String,
        condition: String = "",
        raise: String = "ABORT",
    ) = db.openHelper.writableDatabase.execSQL(
        "CREATE TRIGGER refuse BEFORE $write $condition BEGIN SELECT RAISE($raise, 'refused'); END",
    )

    private fun stack(
        db: TitanDatabase,
        inOneTransaction: Boolean,
    ) = HistoryImportStack(
        db = db,
        preferences = FakeUserPreferencesRepository(),
        clock = Clock { 0 },
        transaction = if (inOneTransaction) RoomTransactionRunner(db) else null,
        foodDrop = FoodDrop(RandomSource { 0 }),
    )

    private fun <T> withDatabase(block: suspend (TitanDatabase) -> T): T {
        val db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext<Context>(),
            TitanDatabase::class.java,
        )
            .allowMainThreadQueries()
            .addCallback(TitanDatabase.foreignKeysCallback)
            .addCallback(TitanDatabase.singleRowProgressCallback)
            .addCallback(TitanDatabase.trainingRollupCallback)
            .build()
        return try {
            runBlocking { block(db) }
        } finally {
            db.close()
        }
    }

    private companion object {
        val REFUSALS = listOf(
            "INSERT ON personal_record",
            "INSERT ON session_xp_claim",
            "UPDATE ON user_progress",
            "UPDATE ON user_progress WHEN NEW.total_xp - OLD.total_xp > ${XpCalculator.XP_PER_SESSION}",
            "INSERT ON achievement",
            "INSERT ON quest_completion",
            "INSERT ON session_loot_claim",
            "INSERT ON collected_item",
            "INSERT ON session_pet_claim",
            "UPDATE ON pet",
            "INSERT ON unlock_drop",
            "INSERT ON pet_unlock",
        )
    }
}
