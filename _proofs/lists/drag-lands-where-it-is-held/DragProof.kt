// proof:target core/ui
package com.titan.core.ui.component

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.time.Duration.Companion.milliseconds

/** `lists/drag-lands-where-it-is-held` for every measured stretch of a list of nine rows. */
class DragProof {

    @Test
    fun `a row lands between the rows it is held between`() {
        for (first in 0 until ROWS) {
            for (last in first until ROWS) {
                for (held in first..last) {
                    for (half in 2 * first..2 * last) {
                        val moves = mutableListOf<Pair<Int, Int>>()
                        val state = ReorderState(1.milliseconds, { from, to -> moves += from to to }, {}, itemCount = ROWS)
                        for (index in first..last) state.place(index, index, Rect(0f, index * HEIGHT, 1f, (index + 1) * HEIGHT))
                        state.lift(held, centre(2 * held))
                        state.dragTo(centre(half))

                        val slot = if (half > 2 * held) half / 2 else (half + 1) / 2
                        assertEquals("$first..$last, $held at $half", listOfNotNull((held to slot).takeIf { slot != held }), moves)
                    }
                }
            }
        }
    }

    /** The middle of a row for an even [half], the edge between two for an odd one. */
    private fun centre(half: Int): Float = (half + 1) * HEIGHT / 2

    private companion object {
        const val ROWS = 9
        const val HEIGHT = 64f
    }
}
