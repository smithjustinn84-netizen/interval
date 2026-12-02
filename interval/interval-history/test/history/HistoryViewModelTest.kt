@file:OptIn(ExperimentalCoroutinesApi::class)

package dev.justinsmith.interval.history

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.justinsmith.interval.fakes.DAY_MILLIS
import dev.justinsmith.interval.fakes.FakeStorage
import dev.justinsmith.interval.fakes.FixedTimestampFormatter
import dev.justinsmith.interval.fakes.MainDispatcherTest
import dev.justinsmith.interval.fakes.TODAY
import dev.justinsmith.interval.fakes.hiitPreset
import dev.justinsmith.interval.fakes.noonOf
import dev.justinsmith.interval.fakes.tabataPreset
import dev.justinsmith.interval.model.BodySettings
import dev.justinsmith.interval.model.PerceivedEffort
import dev.justinsmith.interval.model.PlanSchedule
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.model.asPlan
import dev.justinsmith.interval.timer.Activity
import dev.justinsmith.interval.timer.Effort
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.builtInFlows
import dev.justinsmith.interval.timer.epochDayOf
import dev.justinsmith.interval.timer.estimateCalories
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.timer.sameShape
import dev.justinsmith.interval.timer.weekdayOf
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.fakes.FakeLiftStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

private val tabata = tabataPreset.config
private val hiit = hiitPreset

// Thursday 15 October 2026, and the Monday of its week.
private val MONDAY = TODAY - 3

class HistoryViewModelTest : MainDispatcherTest() {
    private var clock = noonOf(TODAY)
    private val repository = FakeStorage().repository(now = { clock })
    private val lift = FakeLiftStorage()
    private val bells = lift.repository(now = { clock })
    private val viewModel by lazy {
        HistoryViewModel(
            repository.history,
            repository.presets,
            repository.flows,
            repository.plans,
            repository.settings,
            bells.sessions,
            bells.sessions,
            FixedTimestampFormatter,
            clock = { clock },
            computation = dispatcher,
        )
    }

    private fun at(day: Long) {
        clock = noonOf(day)
    }

    @Test
    fun `workouts are grouped by day newest first and name their preset`() {
        // Calories are covered below; off here, the rows compare whole.
        repository.settings.updateAppSettings { it.copy(body = it.body.copy(weightKg = null)) }
        val custom = IntervalConfig(prepSeconds = 0, workSeconds = 25, restSeconds = 5, rounds = 4)
        at(TODAY - 10)
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        at(TODAY - 1)
        repository.history.recordWorkout(custom, custom.totalSeconds)
        repository.history.recordWorkout(tabata, elapsedSeconds = 90, endedEarly = true)
        at(TODAY)

        val sections = viewModel.state.value.sections
        assertEquals(listOf(HistoryDay.Yesterday, HistoryDay.On("day ${TODAY - 10}")), sections.map { it.day })
        assertEquals(listOf(TODAY - 1, TODAY - 10), sections.map { it.dayNumber })
        val time = "at ${noonOf(TODAY - 1)}"
        val (ended, customRow) = sections[0].items
        assertEquals(HistoryItem("Tabata", tabata, endedEarly = true, time = time, total = "1:30", id = 3), ended)
        assertEquals(HistoryItem(null, custom, endedEarly = false, time = time, total = "1:55", id = 2), customRow)
    }

    @Test
    fun `kettlebell sessions are listed with the interval workouts and counted in the week`() {
        repository.settings.updateAppSettings { it.copy(body = it.body.copy(weightKg = null)) }
        at(TODAY)
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        val finished = TODAY * DAY_MILLIS + DAY_MILLIS / 4
        lift.finished("b1", "Swings and get-ups", finished - 1_570_000, finished, 24.0 to 10)

        val state = viewModel.state.value
        val (interval, swings) = state.sections.single().items
        assertEquals("Tabata", interval.presetName)
        assertEquals(null, interval.liftUid)
        assertEquals(
            HistoryItem(
                "Swings and get-ups",
                IntervalConfig(activity = Activity.Kettlebell),
                endedEarly = false,
                time = "at ${TODAY * DAY_MILLIS + DAY_MILLIS / 4}",
                total = "26:10",
                liftUid = "b1",
                hasPr = true,
            ),
            swings,
        )
        // Two workouts, one day trained: the week and the summary both count days.
        assertEquals(1, state.weekCount)
        assertEquals(1, state.summary.days)
    }

    @Test
    fun `today's workouts are headed Today`() {
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        assertEquals(listOf(HistoryDay.Today), viewModel.state.value.sections.map { it.day })
    }

    @Test
    fun `the week runs Monday to Sunday and counts only its own days`() {
        at(MONDAY - 1)
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        at(MONDAY)
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        repository.history.recordWorkout(tabata, elapsedSeconds = 60)
        at(TODAY)

        val state = viewModel.state.value
        // Two workouts on the Monday are one day trained.
        assertEquals(1, state.weekCount)
        assertEquals(300, state.summary.totalSeconds)
        assertEquals((1..7).toList(), state.week.map { it.weekday })
        assertEquals(listOf(true, false, false, false, false, false, false), state.week.map { it.seconds > 0 })
        assertEquals(listOf(false, false, false, true, false, false, false), state.week.map { it.today })
        assertEquals(DayState.Done, state.week.first().state)
    }

    @Test
    fun `calories show only with a weight`() {
        repository.settings.updateAppSettings { it.copy(body = it.body.copy(weightKg = null)) }
        repository.history.recordWorkout(tabata, tabata.totalSeconds, workSeconds = 160)
        assertNull(viewModel.state.value.summary.calories)
        assertNull(viewModel.state.value.sections.single().items.single().calories)

        repository.settings.updateAppSettings { it.copy(body = BodySettings(weightKg = 70.0, effort = Effort.Hard)) }
        val expected = estimateCalories(160, tabata.totalSeconds - 160, 70.0, Effort.Hard)
        assertEquals(expected, viewModel.state.value.sections.single().items.single().calories)
        assertEquals(expected, viewModel.state.value.summary.calories)
    }

    @Test
    fun `a weekly plan is up next and its workout reads as planned once done`() {
        at(MONDAY)
        repository.plans.planWeekly(hiit.asPlan(), setOf(4, 5))
        at(TODAY)
        val before = viewModel.state.value
        assertEquals(listOf(TODAY, TODAY + 1), before.upNext.map { it.epochDay })
        assertEquals(listOf(HistoryDay.Today, HistoryDay.Tomorrow), before.upNext.map { it.day })
        assertEquals(DayState.Planned, before.week[3].state)
        assertTrue(before.hasPlans)
        assertTrue(!before.isEmpty)

        repository.history.recordWorkout(hiit.config, hiit.config.totalSeconds)
        val after = viewModel.state.value
        assertEquals(listOf(TODAY + 1), after.upNext.map { it.epochDay })
        assertTrue(after.sections.single().items.single().planned)
        assertEquals(1, after.summary.plannedDone)
    }

    @Test
    fun `the program followed on Lift is up next today with its next day`() {
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))

        val state = viewModel.state.value
        val next = assertIs<UpNextItem.Lift>(state.upNext.single())
        assertEquals(TODAY, next.epochDay)
        assertEquals(HistoryDay.Today, next.day)
        assertEquals(1, next.programDay?.number)
        assertFalse(next.resume)
        assertTrue(state.hasPlans)
        assertFalse(state.isEmpty)
    }

    @Test
    fun `once a day of a daily program is done today the next one is up tomorrow`() {
        val swings = ProgramKey.BuiltIn(ProgramId.DailySwingsGetUps)
        // Followed first thing, so the session after it counts as its first day.
        clock = TODAY * DAY_MILLIS
        bells.programs.follow(swings)
        val finished = noonOf(TODAY)
        clock = finished
        lift.finished("b1", "Swings", finished - 1_000_000, finished, 16.0 to 10, program = swings)

        val next = assertIs<UpNextItem.Lift>(viewModel.state.value.upNext.single())
        assertEquals(TODAY + 1, next.epochDay)
        assertEquals(HistoryDay.Tomorrow, next.day)
        assertEquals(2, next.programDay?.number)
    }

    @Test
    fun `a program of three days a week leaves the day after its session for rest`() {
        val ladders = ProgramKey.BuiltIn(ProgramId.PressLadders)
        clock = TODAY * DAY_MILLIS
        bells.programs.follow(ladders)
        val finished = noonOf(TODAY)
        clock = finished
        lift.finished("b1", "Press ladders", finished - 1_000_000, finished, 16.0 to 6, program = ladders)

        val state = viewModel.state.value
        val next = assertIs<UpNextItem.Lift>(state.upNext.single())
        assertEquals(TODAY + 2, next.epochDay)
        assertEquals(2, next.programDay?.number)
        // The strip says so too: tomorrow rests and the day after has the program's day on it.
        assertEquals(DayState.Rest, state.week.single { it.epochDay == TODAY + 1 }.state)
        assertEquals(DayState.Planned, state.week.single { it.epochDay == TODAY + 2 }.state)
    }

    @Test
    fun `plans of the program's next day are up next with the days the program comes to`() {
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))
        repository.plans.planWeekly(PlanWorkout.Lift.ProgramDay, setOf(4, 5))

        val upNext = viewModel.state.value.upNext
        assertEquals(listOf(TODAY, TODAY + 1), upNext.map { it.epochDay })
        assertEquals(listOf(1, 2), upNext.map { assertIs<UpNextItem.Lift>(it).programDay?.number })
    }

    @Test
    fun `a session on Lift does the day's plan of one`() {
        repository.plans.planOnce(PlanWorkout.Lift.AnySession, TODAY)
        assertNull(assertIs<UpNextItem.Lift>(viewModel.state.value.upNext.single()).programDay)

        lift.finished("b1", "Swings", noonOf(TODAY) - 600_000, noonOf(TODAY), 24.0 to 10)
        val after = viewModel.state.value
        assertTrue(after.upNext.isEmpty())
        assertTrue(after.sections.single().items.single().planned)
        assertEquals(1, after.summary.plannedDone)
        assertEquals(1, after.weekLifts)
        assertEquals(600, after.week[3].liftSeconds)
    }

    @Test
    fun `the program day comes before an interval plan on the same day`() {
        repository.plans.planOnce(hiit.asPlan(), TODAY)
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))

        val upNext = viewModel.state.value.upNext
        assertIs<UpNextItem.Lift>(upNext[0])
        assertEquals(hiit.name, assertIs<UpNextItem.Planned>(upNext[1]).name)
    }

    @Test
    fun `without a program nothing from Lift is up next`() {
        assertTrue(viewModel.state.value.upNext.none { it is UpNextItem.Lift })
        assertFalse(viewModel.state.value.hasPlans)
    }

    @Test
    fun `a session in progress makes the program day a resume`() {
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))
        bells.sessions.startSession(ProgramKey.BuiltIn(ProgramId.PressLadders))

        val next = assertIs<UpNextItem.Lift>(viewModel.state.value.upNext.single())
        assertTrue(next.resume)
        assertEquals(1, next.programDay?.number)
    }

    @Test
    fun `a free session in progress leaves the program's planned days where they were`() {
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))
        repository.plans.planOnce(PlanWorkout.Lift.ProgramDay, TODAY)
        repository.plans.planOnce(PlanWorkout.Lift.ProgramDay, TODAY + 1)
        bells.sessions.startSession()

        val (open, planned) = viewModel.state.value.upNext.map { assertIs<UpNextItem.Lift>(it) }
        assertTrue(open.resume)
        assertNull(open.programDay)
        assertFalse(planned.resume)
        assertEquals(1, planned.programDay?.number)
    }

    @Test
    fun `starting the program day starts a session of it`() {
        val ladders = ProgramKey.BuiltIn(ProgramId.PressLadders)
        viewModel.startLift(ladders)

        assertEquals(ladders, bells.sessions.active.value?.program)
    }

    @Test
    fun `the goal and streak show once a goal is set`() {
        at(MONDAY - 7)
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        at(TODAY)
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        assertNull(viewModel.state.value.goal)
        assertNull(viewModel.state.value.streak)

        repository.settings.updateAppSettings { it.copy(weeklyGoal = 1) }
        assertEquals(1, viewModel.state.value.goal)
        assertEquals(Streak(current = 2, best = 2), viewModel.state.value.streak)
    }

    @Test
    fun `the month moves back and forth and its range sums its days`() {
        at(epochDayOf(2026, 9, 30))
        repository.history.recordWorkout(tabata, elapsedSeconds = 60)
        at(TODAY)
        repository.history.recordWorkout(tabata, elapsedSeconds = 120)
        viewModel.setRange(TrainingRange.Month)
        val october = viewModel.state.value
        assertEquals("10/2026", october.month.title)
        assertTrue(october.month.current)
        assertEquals(1, october.summary.days)
        assertEquals(35, october.month.cells.size)

        viewModel.shiftMonth(-1)
        val september = viewModel.state.value
        assertEquals("9/2026", september.month.title)
        assertEquals(false, september.month.current)
        assertEquals(60, september.summary.totalSeconds)

        viewModel.setRange(TrainingRange.AllTime)
        assertEquals(2, viewModel.state.value.summary.days)
        assertEquals("day ${epochDayOf(2026, 9, 30)}", viewModel.state.value.summary.since)
    }

    @Test
    fun `a day opens with its plans and a one-off can be removed`() {
        repository.plans.planOnce(hiit.asPlan(), TODAY + 2)
        viewModel.openDay(TODAY + 2)
        val sheet = requireNotNull(viewModel.state.value.daySheet)
        assertEquals(HistoryDay.On("day ${TODAY + 2}"), sheet.day)
        val plan = sheet.plans.single()
        assertEquals(PlanState.Open, plan.state)
        assertEquals(false, plan.weekly)

        viewModel.removePlanned(plan.planId)
        assertEquals(emptyList(), viewModel.state.value.daySheet?.plans)
        assertEquals(emptyList(), repository.plans.planned.value.filter { it.schedule == PlanSchedule.Once(TODAY + 2) })
        viewModel.openDay(null)
        assertNull(viewModel.state.value.daySheet)
    }

    @Test
    fun `a missed weekly plan moves to the free day suggested and reads as moved on both days`() {
        at(TODAY - 8)
        repository.plans.planWeekly(hiit.asPlan(), setOf(weekdayOf(TODAY - 1)))
        at(TODAY)
        viewModel.openDay(TODAY - 1)
        val missed = requireNotNull(viewModel.state.value.daySheet).plans.single()
        assertEquals(PlanState.Missed, missed.state)
        assertTrue(missed.movable)

        viewModel.openMove(missed.planId, TODAY - 1)
        val sheet = requireNotNull(viewModel.state.value.moveSheet)
        assertEquals(TODAY, sheet.days.first().epochDay)
        assertEquals(TODAY, sheet.suggested)

        val move = requireNotNull(viewModel.movePlanned(TODAY + 2))
        assertNull(viewModel.state.value.moveSheet)
        viewModel.openDay(TODAY - 1)
        val left = requireNotNull(viewModel.state.value.daySheet).plans.single()
        assertEquals(PlanState.Moved, left.state)
        assertEquals(TODAY + 2, left.movedTo)
        assertFalse(left.movable)
        viewModel.openDay(TODAY + 2)
        assertEquals(TODAY - 1, requireNotNull(viewModel.state.value.daySheet).plans.single().movedFrom)

        viewModel.unmovePlanned(move)
        viewModel.openDay(TODAY - 1)
        assertEquals(PlanState.Missed, requireNotNull(viewModel.state.value.daySheet).plans.single().state)
    }

    @Test
    fun `the range month and open day come back after the process is gone`() {
        val saved = SavedStateHandle()
        fun history() =
            HistoryViewModel(
                repository.history,
                repository.presets,
                repository.flows,
                repository.plans,
                repository.settings,
                bells.sessions,
                bells.sessions,
                FixedTimestampFormatter,
                clock = { clock },
                savedState = saved,
                computation = dispatcher,
            )
        history().apply {
            setRange(TrainingRange.Month)
            shiftMonth(-1)
            openDay(TODAY - 20)
        }

        val restored = history().state.value
        assertEquals(TrainingRange.Month, restored.range)
        assertEquals("9/2026", restored.month.title)
        assertEquals(HistoryDay.On("day ${TODAY - 20}"), restored.daySheet?.day)
    }

    @Test
    fun `starting a plan puts its shape on the Timer`() {
        viewModel.putOnTimer(hiit.name, hiit.config)
        assertEquals(hiit.config.workSeconds, repository.settings.config.value.workSeconds)
        assertEquals(hiit.config.rounds, repository.settings.config.value.rounds)
    }

    @Test
    fun `the headings and the week move on at midnight with the screen open`() = runTest {
        val main = UnconfinedTestDispatcher(testScheduler)
        Dispatchers.setMain(main)
        // Sunday night, then Monday: a new week.
        val sunday = MONDAY + 6
        clock = sunday * DAY_MILLIS + DAY_MILLIS - 1_000
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        val viewModel =
            HistoryViewModel(
                repository.history,
                repository.presets,
                repository.flows,
                repository.plans,
                repository.settings,
                bells.sessions,
                bells.sessions,
                FixedTimestampFormatter,
                clock = { clock },
                computation = main,
            )
        assertEquals(listOf(HistoryDay.Today), viewModel.state.value.sections.map { it.day })
        assertEquals(1, viewModel.state.value.weekCount)

        clock = (sunday + 1) * DAY_MILLIS
        advanceTimeBy(60_001)

        assertEquals(listOf(HistoryDay.Yesterday), viewModel.state.value.sections.map { it.day })
        assertEquals(0, viewModel.state.value.weekCount)
        assertEquals(sunday + 1, viewModel.state.value.week.first().epochDay)
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `the screen starts from loading until the first state is built`() = runTest {
        Dispatchers.setMain(UnconfinedTestDispatcher(testScheduler))
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        val computation = StandardTestDispatcher(testScheduler)
        val viewModel =
            HistoryViewModel(
                repository.history,
                repository.presets,
                repository.flows,
                repository.plans,
                repository.settings,
                bells.sessions,
                bells.sessions,
                FixedTimestampFormatter,
                clock = { clock },
                computation = computation,
            )
        assertSame(HistoryUiState.Loading, viewModel.state.value)
        assertFalse(viewModel.state.value.isEmpty)

        runCurrent()

        assertFalse(viewModel.state.value.loading)
        assertEquals(listOf(HistoryDay.Today), viewModel.state.value.sections.map { it.day })
        viewModel.viewModelScope.cancel()
    }

    @Test
    fun `a Timer step changes the choices and rebuilds nothing else`() {
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        val before = viewModel.state.value

        repository.settings.updateConfig { it.copy(workSeconds = it.workSeconds + 5) }

        val after = viewModel.state.value
        assertSame(before.sections, after.sections)
        assertSame(before.week, after.week)
        assertEquals(repository.settings.config.value, after.choices.first().preset.config)
    }

    @Test
    fun `opening a day keeps the log's lists as they were`() {
        // The screen compares these by instance where the compiler can't tell they are stable (iOS): kept, the
        // rows under the day's sheet compose nothing again as it opens.
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        val before = viewModel.state.value

        viewModel.openDay(TODAY)

        val after = viewModel.state.value
        assertTrue(after.daySheet != null)
        assertSame(before.sections, after.sections)
        assertSame(before.week, after.week)
        assertSame(before.month, after.month)
        assertSame(before.upNext, after.upNext)
    }

    @Test
    fun `a flow done is named in the log and counted as mobility in the week`() {
        val flow = builtInFlows.first()
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        repository.history.recordWorkout(flow.config(prepSeconds = 3), elapsedSeconds = 473)

        val state = viewModel.state.value
        assertEquals(listOf(flow.name, "Tabata"), state.sections.single().items.map { it.presetName })
        // Both today: one day trained, one workout of it mobility.
        assertEquals(1 to 1, state.weekCount to state.weekMobility)
        assertEquals(WeekGoal(count = 1, mobility = 1, intervals = 1), state.weekGoal)
        assertEquals(flow.name, state.mostDone.first { it.config.sameShape(flow.config) }.name)
    }

    @Test
    fun `the flow Today suggests before a class is not in History's up next`() {
        repository.plans.planOnce(PlanWorkout.SportDay(Sport.Bjj), TODAY)

        val upNext = viewModel.state.value.upNext
        assertIs<UpNextItem.SportDay>(upNext.single())
    }

    @Test
    fun `a sport logged is a row of its day in the log and on its day's sheet`() {
        repository.history.recordWorkout(tabata, tabata.totalSeconds)
        repository.plans.planOnce(PlanWorkout.SportDay(Sport.Bjj), MONDAY)
        viewModel.logSport(Sport.Bjj, MONDAY)
        viewModel.logSport(Sport.Climbing, TODAY)
        viewModel.openDay(MONDAY)

        val state = viewModel.state.value
        assertEquals(listOf(TODAY, MONDAY), state.sections.map { it.dayNumber })
        assertEquals(listOf(listOf(Sport.Climbing), listOf(Sport.Bjj)), state.sections.map { it.sports })
        assertEquals(listOf(1, 0), state.sections.map { it.items.size })
        // The Monday and today: two days trained, two sports logged.
        assertEquals(2, state.weekCount)
        assertEquals(2, state.weekSports)
        val sheet = requireNotNull(state.daySheet)
        assertEquals(listOf(Sport.Bjj), sheet.sports)
        assertEquals(PlanState.Done, sheet.plans.single().state)

        viewModel.unlogSport(Sport.Bjj, MONDAY)
        val after = requireNotNull(viewModel.state.value.daySheet)
        assertEquals(emptyList(), after.sports)
        // Gone by unlogged, it is not missed.
        assertEquals(PlanState.Passed, after.plans.single().state)
        assertEquals(listOf(TODAY), viewModel.state.value.sections.map { it.dayNumber })
    }

    @Test
    fun `a workout logged by hand on a day gone by goes on it in full and does its plan`() {
        repository.plans.planOnce(tabataPreset.asPlan(), TODAY - 2)
        val uid = viewModel.logWorkout(tabata, TODAY - 2)
        viewModel.openDay(TODAY - 2)

        val state = viewModel.state.value
        val sheet = requireNotNull(state.daySheet)
        assertEquals(PlanState.Done, sheet.plans.single().state)
        val row = sheet.workouts.single()
        assertEquals("Tabata", row.presetName)
        assertEquals(formatClock(tabata.totalSeconds), row.total)
        assertEquals("at ${noonOf(TODAY - 2)}", row.time)
        assertTrue(row.planned)
        assertFalse(row.endedEarly)
        assertEquals(1, state.weekCount)

        viewModel.unlogWorkout(uid)
        val after = requireNotNull(viewModel.state.value.daySheet)
        assertEquals(emptyList(), after.workouts)
        assertEquals(PlanState.Missed, after.plans.single().state)
        assertEquals(0, viewModel.state.value.weekCount)
    }

    @Test
    fun `a flow logged by hand today is dated now and the flows are offered`() {
        val flow = builtInFlows.first()
        viewModel.logWorkout(flow.config, TODAY)

        assertEquals(clock, repository.history.history.value.single().finishedAtEpochMillis)
        val state = viewModel.state.value
        assertEquals(flow.name, state.sections.single().items.single().presetName)
        assertEquals(1 to 1, state.weekCount to state.weekMobility)
        assertEquals(builtInFlows, state.flows)
    }

    @Test
    fun `the program's next day logged as planned on a day gone by goes on it and moves the program on`() {
        at(TODAY - 5)
        val ladders = ProgramKey.BuiltIn(ProgramId.PressLadders)
        bells.programs.follow(ladders)
        at(TODAY)
        repository.plans.planOnce(PlanWorkout.Lift.ProgramDay, TODAY - 2)
        viewModel.openDay(TODAY - 2)
        val before = viewModel.state.value
        assertEquals(TODAY - 5, before.liftLog?.from)
        assertEquals(1, before.daySheet?.liftDay?.number)

        val uid = assertNotNull(viewModel.logLiftDay("Press", TODAY - 2))
        val session = bells.sessions.sessions.value.single()
        assertEquals(noonOf(TODAY - 2), session.finishedAtEpochMillis)
        assertEquals(1, session.day)
        val state = viewModel.state.value
        val sheet = requireNotNull(state.daySheet)
        assertEquals(PlanState.Done, sheet.plans.single().state)
        assertEquals("Press", sheet.workouts.single().presetName)
        assertEquals(1, state.weekLifts)
        assertEquals(2, state.programDay?.number)
        // Its days stay in order: none is logged before the one just logged, nor before the program was taken up.
        assertEquals(TODAY - 2, state.liftLog?.from)
        assertNull(state.liftLog?.on(TODAY - 3))
        assertNull(state.liftLog?.on(TODAY + 1))
        assertEquals(2, state.liftLog?.on(TODAY)?.number)

        viewModel.unlogLiftDay(uid)
        assertTrue(bells.sessions.sessions.value.isEmpty())
        assertEquals(1, viewModel.state.value.programDay?.number)
        assertEquals(PlanState.Missed, viewModel.state.value.daySheet?.plans?.single()?.state)
    }

    @Test
    fun `a day of the program logged as planned today is dated now and nothing is offered with none followed`() {
        assertNull(viewModel.state.value.liftLog)
        assertNull(viewModel.logLiftDay("Press", TODAY))
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))
        assertNotNull(viewModel.logLiftDay("Press", TODAY))
        assertEquals(clock, bells.sessions.sessions.value.single().finishedAtEpochMillis)
    }

    @Test
    fun `no day of the program is offered to log while a session of it is under way`() {
        val ladders = ProgramKey.BuiltIn(ProgramId.PressLadders)
        bells.programs.follow(ladders)
        assertNotNull(viewModel.state.value.liftLog)
        bells.sessions.startSession(ladders)
        assertNull(viewModel.state.value.liftLog)
        bells.sessions.discardSession()
        bells.sessions.startSession()
        assertNotNull(viewModel.state.value.liftLog)
    }

    @Test
    fun `on a class day up next leads with the class and the program's day follows`() {
        bells.programs.follow(ProgramKey.BuiltIn(ProgramId.PressLadders))
        repository.plans.planOnce(PlanWorkout.SportDay(Sport.Bjj), TODAY)

        val upNext = viewModel.state.value.upNext
        assertIs<UpNextItem.SportDay>(upNext.first())
        assertIs<UpNextItem.Lift>(upNext.last())
    }

    @Test
    fun `all time filters by kind PRs and text search and restores from saved state`() {
        val flow = builtInFlows.first()
        at(TODAY - 2)
        val uid = repository.history.recordWorkout(tabata, tabata.totalSeconds)
        repository.history.reflectOnWorkout(uid, PerceivedEffort.Hard, "Crispy sprints")
        lift.finished("l1", "Swings", noonOf(TODAY - 2), noonOf(TODAY - 2) + 600_000, 24.0 to 10)

        at(TODAY - 1)
        repository.history.recordWorkout(flow.config(prepSeconds = 3), elapsedSeconds = 400)
        // Lighter than l1: not a PR.
        lift.finished("l2", "Light swings", noonOf(TODAY - 1), noonOf(TODAY - 1) + 600_000, 16.0 to 5)
        viewModel.logSport(Sport.Bjj, TODAY - 1)

        at(TODAY)
        viewModel.setRange(TrainingRange.AllTime)
        assertEquals(2, viewModel.state.value.sections.size)

        viewModel.setFilter(LogFilter.Strength)
        assertEquals(
            listOf("Light swings", "Swings"),
            viewModel.state.value.sections.flatMap { it.items }.map { it.presetName },
        )
        assertTrue(viewModel.state.value.sections.all { it.sports.isEmpty() })

        viewModel.setFilter(LogFilter.Prs)
        assertEquals(listOf("Swings"), viewModel.state.value.sections.flatMap { it.items }.map { it.presetName })
        assertTrue(viewModel.state.value.sections.single().items.single().hasPr)

        viewModel.setFilter(LogFilter.Conditioning)
        assertEquals(listOf("Tabata"), viewModel.state.value.sections.flatMap { it.items }.map { it.presetName })

        viewModel.setFilter(LogFilter.Mobility)
        assertEquals(listOf(flow.name), viewModel.state.value.sections.flatMap { it.items }.map { it.presetName })

        viewModel.setFilter(LogFilter.Sport)
        assertEquals(listOf(Sport.Bjj), viewModel.state.value.sections.flatMap { it.sports })
        assertTrue(viewModel.state.value.sections.all { it.items.isEmpty() })

        // Text search matches notes, sport names, and Lift exercise keys.
        viewModel.clearFilters()
        viewModel.setQuery("crispy")
        assertEquals(listOf("Tabata"), viewModel.state.value.sections.flatMap { it.items }.map { it.presetName })

        viewModel.setQuery("bjj")
        assertEquals(listOf(Sport.Bjj), viewModel.state.value.sections.flatMap { it.sports })

        viewModel.setQuery("nothing matches this")
        assertTrue(viewModel.state.value.filteredEmpty)
        assertFalse(viewModel.state.value.isEmpty)

        // Switching back to Week ignores the All-time filter.
        viewModel.setRange(TrainingRange.Week)
        assertEquals(2, viewModel.state.value.sections.size)
        assertFalse(viewModel.state.value.filteredEmpty)

        // SavedStateHandle restores filter and query.
        val saved = SavedStateHandle()
        val first = HistoryViewModel(
            repository.history,
            repository.presets,
            repository.flows,
            repository.plans,
            repository.settings,
            bells.sessions,
            bells.sessions,
            FixedTimestampFormatter,
            { clock },
            savedState = saved,
            computation = UnconfinedTestDispatcher(),
        )
        first.setRange(TrainingRange.AllTime)
        first.setFilter(LogFilter.Strength)
        first.setQuery("light")
        val restored = HistoryViewModel(
            repository.history,
            repository.presets,
            repository.flows,
            repository.plans,
            repository.settings,
            bells.sessions,
            bells.sessions,
            FixedTimestampFormatter,
            { clock },
            savedState = saved,
            computation = UnconfinedTestDispatcher(),
        )
        assertEquals(LogFilter.Strength, restored.state.value.filter)
        assertEquals("light", restored.state.value.query)
        assertEquals(listOf("Light swings"), restored.state.value.sections.flatMap { it.items }.map { it.presetName })
    }
}
