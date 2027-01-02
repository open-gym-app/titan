// proof:target core/domain
package com.titan.core.domain.superset

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** `supersets/grouping-stays-valid` for every grouping of up to six exercises over three ids. */
class GroupingProof {

    @Test
    fun `every operation leaves a valid grouping`() {
        for (length in 0..6) {
            for (grouping in groupings(length)) {
                val normalized = Supersets.normalize(grouping)
                assertEquals(normalized, Supersets.normalize(normalized))
                assertValid(Supersets.tear(grouping))
                if (!Supersets.validate(normalized).isValid) continue
                for (index in -1..length) {
                    assertValid(Supersets.split(normalized, index))
                    Supersets.join(normalized, index).onSuccess(::assertValid)
                    for (end in index + 1..length) {
                        Supersets.form(normalized, (index..end).toSet()).onSuccess(::assertValid)
                    }
                }
            }
        }
    }

    private fun assertValid(grouping: List<Int?>) = assertTrue("$grouping", Supersets.validate(grouping).isValid)

    private fun groupings(length: Int): List<List<Int?>> =
        (1..length).fold(listOf(emptyList())) { shorter, _ -> shorter.flatMap { start -> listOf(null, 0, 1, 5).map { start + it } } }
}
