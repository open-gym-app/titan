// proof:target core/data
package com.titan.core.data.db

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.text.Normalizer

/** `library/search-is-literal` for every short name and query over an alphabet with the special characters. */
class LiteralSearchProof : RoomTestBase() {

    @Test
    fun `a search finds the names that contain it`() =
        runBlocking {
            val dao = db.exerciseDao()
            val names = texts(length = 3)
            names.forEach { dao.insert(exercise(name = it, machineBrand = null)) }

            for (query in texts(length = 1) + texts(length = 2) + texts(length = 3)) {
                assertEquals(
                    query,
                    names.filter { folded(query) in folded(it) }.toSet(),
                    dao.searchByPartialName(query).first().map { it.name }.toSet(),
                )
            }
        }

    private fun folded(text: String): String = Normalizer.normalize(text, Normalizer.Form.NFC).lowercase()

    private fun texts(length: Int): List<String> =
        (1..length).fold(listOf("")) { shorter, _ -> shorter.flatMap { text -> ALPHABET.map { text + it } } }

    private companion object {
        const val ALPHABET = "aeB%_\\'éÉ\u0301"
    }
}
