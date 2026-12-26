package dev.justinsmith.interval.ui

import kotlin.test.Test
import kotlin.test.assertEquals

class JoinedLinesTest {
    @Test
    fun `parts share a line while they fit with the dots between them`() {
        assertEquals(listOf(0..2), joinedLines(listOf(40, 30, 20), dot = 5, max = 100))
        assertEquals(listOf(0..1, 2..2), joinedLines(listOf(40, 30, 20), dot = 5, max = 99))
    }

    @Test
    fun `a part wider than the line has lines of its own`() {
        assertEquals(listOf(0..0, 1..1, 2..2), joinedLines(listOf(10, 140, 10), dot = 5, max = 100))
    }

    @Test
    fun `one part is one line and none is none`() {
        assertEquals(listOf(0..0), joinedLines(listOf(140), dot = 5, max = 100))
        assertEquals(emptyList(), joinedLines(emptyList(), dot = 5, max = 100))
    }
}
