package dev.justinsmith.interval.history

import kotlin.test.Test
import kotlin.test.assertEquals

class DayMarksTest {
    @Test
    fun `no two kinds of training share a shape`() {
        assertEquals(WorkoutKind.entries.size, WorkoutKind.entries.map { kindShape(it) }.toSet().size)
    }

    @Test
    fun `a done day takes the shape of what most of its time went on`() {
        val day = DayCell(0, weekday = 1, dayOfMonth = 1, state = DayState.Done, seconds = 1200, today = false)
        assertEquals(kindShape(WorkoutKind.Conditioning), doneShape(day))
        assertEquals(kindShape(WorkoutKind.Strength), doneShape(day.copy(liftSeconds = 900)))
        assertEquals(kindShape(WorkoutKind.Mobility), doneShape(day.copy(mobilitySeconds = 900)))
        assertEquals(kindShape(WorkoutKind.Sport), doneShape(day.copy(seconds = 0, sportLogged = true)))
    }
}
