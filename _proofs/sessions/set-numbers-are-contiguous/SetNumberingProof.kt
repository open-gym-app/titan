// proof:target core/domain
package com.titan.core.domain.usecase

import com.titan.core.domain.fake.aSet
import org.junit.Assert.assertEquals
import org.junit.Test

/** `sessions/set-numbers-are-contiguous` for every table of up to five sets numbered 0 to 6. */
class SetNumberingProof {

    @Test
    fun `a renumbered table counts up from its first number`() {
        for (numbers in tables(length = 5)) {
            for (from in 1..3) {
                val sets = numbers.mapIndexed { index, number -> aSet(id = index + 1L, setNumber = number) }
                val rewritten = SetNumbering.renumber(sets, now = 9, from = from).associateBy { it.id }
                val after = sets.map { rewritten[it.id] ?: it }

                assertEquals(List(sets.size) { from + it }, after.map { it.setNumber })
                assertEquals(sets.filterIndexed { index, set -> set.setNumber != from + index }.map { it.id }.toSet(), rewritten.keys)
                assertEquals(emptyList<Any>(), SetNumbering.renumber(after, now = 10, from = from))
            }
        }
    }

    private fun tables(length: Int): List<List<Int>> =
        (1..length).runningFold(listOf(emptyList<Int>())) { shorter, _ -> shorter.flatMap { start -> (0..6).map { start + it } } }.flatten()
}
