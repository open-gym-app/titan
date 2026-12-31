package com.titan.core.domain.text

import org.junit.Assert.assertEquals
import org.junit.Test

/** Accents joined to their letters. */
class ComposedTextTest {

    @Test
    fun `a letter and a combining accent become one character, and the rest stays`() {
        assertEquals("S\u00e9ance 100%", "Se\u0301ance 100%".composed())
        assertEquals("S\u00e9ance", "S\u00e9ance".composed())
        assertEquals("x\u0301", "x\u0301".composed())
        assertEquals("", "".composed())
    }
}
