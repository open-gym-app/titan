// proof:target core/data
package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

/** `sessions/layout-never-collides` for every order of five exercises, written in every rotation, unmoved rows left out. */
class LayoutProof : RoomTestBase() {

    @Test
    fun `every reorder is accepted and lands as asked`() =
        runBlocking {
            val bench = db.exerciseDao().insert(exercise())
            val sessionId = db.workoutSessionDao().insert(session())
            val dao = db.sessionExerciseDao()
            repeat(COUNT) { dao.insert(sessionExercise(sessionId, bench, position = it)) }

            for (order in permutations((0 until COUNT).toList())) {
                for (rotation in 0 until COUNT) {
                    val stored = dao.getBySession(sessionId).first()
                    val moved = order.mapIndexed { position, from -> stored[from].copy(position = position) }
                    val changed = moved.filterIndexed { position, row -> stored[position].id != row.id }
                    val shift = if (changed.isEmpty()) 0 else rotation % changed.size

                    dao.rewriteLayout(changed.drop(shift) + changed.take(shift))

                    assertEquals(moved, dao.getBySession(sessionId).first())
                }
            }
        }

    private fun permutations(items: List<Int>): List<List<Int>> =
        if (items.isEmpty()) listOf(emptyList()) else items.flatMap { first -> permutations(items - first).map { listOf(first) + it } }

    private companion object {
        const val COUNT = 5
    }
}
