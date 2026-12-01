package dev.justinsmith.interval.today

import dev.justinsmith.interval.history.HistoryDay
import dev.justinsmith.interval.history.UpNextItem
import dev.justinsmith.interval.history.todayAgenda
import dev.justinsmith.interval.model.Sport
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** When the day's card offers the sparring timer. */
class SparringOfferTest {
    private fun plan(vararg steps: UpNextItem, done: List<DoneStep> = emptyList()) =
        todayPlan(todayAgenda(steps.toList()), done)

    private fun sportToday(sport: Sport) = UpNextItem.SportDay(planId = 1, epochDay = 0, HistoryDay.Today, sport)

    @Test
    fun `a BJJ day offers it with the class still to log and once it is logged`() {
        assertTrue(plan(sportToday(Sport.Bjj)).sparring)
        assertTrue(plan(done = listOf(DoneStep.SportLogged(Sport.Bjj))).sparring)
    }

    @Test
    fun `no other day does`() {
        assertFalse(plan().sparring)
        assertFalse(plan(sportToday(Sport.Climbing)).sparring)
        assertFalse(plan(done = listOf(DoneStep.SportLogged(Sport.Running))).sparring)
    }
}
