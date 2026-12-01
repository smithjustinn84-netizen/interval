@file:OptIn(ExperimentalCoroutinesApi::class)

package dev.justinsmith.interval.today

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import co.touchlab.kermit.Logger
import dev.justinsmith.interval.data.Backups
import dev.justinsmith.interval.data.FlowStore
import dev.justinsmith.interval.data.HistoryStore
import dev.justinsmith.interval.data.PlanStore
import dev.justinsmith.interval.data.PresetStore
import dev.justinsmith.interval.data.SettingsStore
import dev.justinsmith.interval.history.DayCell
import dev.justinsmith.interval.history.DayState
import dev.justinsmith.interval.history.Lifting
import dev.justinsmith.interval.history.PlanMove
import dev.justinsmith.interval.history.TodayAgenda
import dev.justinsmith.interval.history.TrainingLog
import dev.justinsmith.interval.history.UpNextItem
import dev.justinsmith.interval.history.WeekGoal
import dev.justinsmith.interval.history.WorkoutNames
import dev.justinsmith.interval.history.asLiftWorkouts
import dev.justinsmith.interval.history.dayCell
import dev.justinsmith.interval.history.keptFrom
import dev.justinsmith.interval.history.lifting
import dev.justinsmith.interval.history.todayAgenda
import dev.justinsmith.interval.history.upNext
import dev.justinsmith.interval.history.withProgramDay
import dev.justinsmith.interval.model.AppSettings
import dev.justinsmith.interval.model.HistoryEntry
import dev.justinsmith.interval.model.LoggedSport
import dev.justinsmith.interval.model.PlanWorkout
import dev.justinsmith.interval.model.PlannedWorkout
import dev.justinsmith.interval.model.Sport
import dev.justinsmith.interval.model.backupDue
import dev.justinsmith.interval.plan.MoveSheet
import dev.justinsmith.interval.plan.moveSheet
import dev.justinsmith.interval.platform.DAY_CHECK_MILLIS
import dev.justinsmith.interval.platform.TimestampFormatter
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.platform.days
import dev.justinsmith.interval.storage.catchingFailures
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Preset
import dev.justinsmith.interval.timer.SparringSetup
import dev.justinsmith.interval.timer.matRoundsIntervals
import dev.justinsmith.lift.data.LiftActivity
import dev.justinsmith.lift.data.LiftReadiness
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.ReadinessReason
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.runningReduce
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val KEY_MINUTES = "home_minutes"
private val log = Logger.withTag("Today")
private const val KEY_MOVING = "home_moving"

/**
 * What the Today tab shows: this week against the goal, what is up next, and the presets that fit the
 * [minutes] picked.
 */
data class HomeUiState(
    /** Monday to Sunday of this week. */
    val week: List<DayCell> = emptyList(),
    val weekGoal: WeekGoal = WeekGoal(),
    /** What is still to do, soonest first; [agenda] is how the tab leads with it. Empty with nothing planned. */
    val upNext: List<UpNextItem> = emptyList(),
    /** Something is planned or a program is followed, whether or not any of it is still to do: not the first run. */
    val hasPlans: Boolean = false,
    val minutes: Int = DEFAULT_PICK_MINUTES,
    /** The program's next day, first among the picks while it fits the minutes. */
    val strength: StrengthPick? = null,
    val picks: List<QuickPick> = emptyList(),
    /** The First week card, while it is on: null for anyone it was never shown to, and once it is hidden. */
    val firstWeek: FirstWeek? = null,
    /** Whether to ask to back up the log: a month since the last backup, with something new in it ([backupDue]). */
    val backupDue: Boolean = false,
    /** What is done today, oldest first: the ticks on the day's card. */
    val done: List<DoneStep> = emptyList(),
    /** Why today is a day to take easier, as Lift reads it; null on any other. */
    val taxed: ReadinessReason? = null,
    /** Whether the program's next day has an easier plan to start it with, on a taxed day. */
    val easier: Boolean = false,
    /** The sparring timer as it was last set, which a BJJ day's card offers and its sheet opens on. */
    val sparring: SparringSetup = SparringSetup(),
    /** The sheet moving one of today's plans to a day after, while it is open. */
    val moveSheet: MoveSheet? = null,
    /** Not built yet: the screen waits rather than taking it for a day with nothing planned. */
    val loading: Boolean = false,
) {
    /** What leads the tab, with its Start or its Log it, what else today holds beside it, and what comes after. */
    val agenda: TodayAgenda = todayAgenda(upNext)

    /** The day in order, as the tab lays it out: what is done, the steps still to do, and what can wait. */
    val plan: TodayPlan = todayPlan(agenda, done)

    companion object {
        /** What the screen shows until the first state is built. */
        val Loading = HomeUiState(loading = true)
    }
}

/**
 * Today, the app's first tab: the answer to "what now?" from what the log, the plan and Lift already know. The
 * week and what is up next are History's own ([TrainingLog], [TimestampFormatter.upNext]), built on [computation]
 * as History builds them and checked every [dayCheckMillis] so they move on at midnight; the presets by time are
 * worked out apart, so a length picked rebuilds nothing else. The length picked is kept in the entry's saved state.
 *
 * It starts nothing itself: [putOnTimer] and [startLift] set up what the page about to open runs, as History's
 * Up next does.
 */
@Suppress("detekt.TooManyFunctions") // One function per thing Today can do, from Start to the ask to back up.
class HomeViewModel(
    private val historyStore: HistoryStore,
    private val presetStore: PresetStore,
    flowStore: FlowStore,
    private val planStore: PlanStore,
    private val settingsStore: SettingsStore,
    private val lift: LiftActivity,
    private val readiness: LiftReadiness,
    private val timestamps: TimestampFormatter,
    private val clock: WallClock,
    private val backups: Backups,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    dayCheckMillis: Long = DAY_CHECK_MILLIS,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    /** The length picked by hand; null until one is, and again once the session's length is set anew. */
    private val picked = MutableStateFlow(savedState.get<Int>(KEY_MINUTES)?.takeIf { it in PICK_MINUTES })

    /** The session's length from Set up, where it is one Today offers. */
    private val session = settingsStore.appSettings
        .map { app -> app.sessionMinutes?.takeIf { it in PICK_MINUTES } }
        .distinctUntilChanged()

    private val minutes = combine(picked, session) { picked, session -> picked ?: session ?: DEFAULT_PICK_MINUTES }

    // The dates are formatted here, which outlives a language change, so they are formatted again when it changes.
    private val locale = MutableStateFlow<String?>(null)

    private val days = clock.days(timestamps, dayCheckMillis)

    /** The plan of today's the move sheet is moving, by its id, kept in the entry's saved state. */
    private val moving = MutableStateFlow(savedState.get<Long>(KEY_MOVING))

    private val built = combine(
        combine(historyStore.history, historyStore.sportDays, lift.lifting(), ::Triple),
        planStore.planned,
        settingsStore.appSettings,
        combine(presetStore.presets, flowStore.flows, ::WorkoutNames),
        combine(days, locale, moving) { _, _, moving -> moving },
    ) { (history, sports, lifting), planned, app, names, moving ->
        buildState(history, sports, lifting, planned, app, names, moving)
    }

    /** Lift's reading of the day, taken again as the day turns: it goes by the clock. */
    private val ready = days.flatMapLatest {
        combine(readiness.taxedBy, readiness.easierAhead) { taxed, easier -> taxed to (easier && taxed != null) }
    }.distinctUntilChanged()

    private val picks = combine(
        presetStore.presets,
        flowStore.flows,
        settingsStore.config,
        minutes,
        lift.lifting(),
    ) { presets, flows, onTimer, minutes, lifting ->
        val strength = strengthPick(lifting.programDay, lifting.restSeconds, minutes, lifting.inProgress)
        // With the program's day among them, a preset fewer: four rows at most.
        val shown = if (strength == null) PICKS_SHOWN else PICKS_SHOWN - 1
        Picked(minutes, strength, presets.fitting(minutes, onTimer, flows, shown), onTimer.prepSeconds)
    }

    val state: StateFlow<HomeUiState> =
        combine(built, picks, ready) { state, picked, (taxed, easier) ->
            // A flow suggested runs after the get-ready the Timer is set to, as one picked by time does.
            val upNext = state.upNext.map {
                if (it is UpNextItem.Flow) {
                    it.copy(
                        totalSeconds = it.flow.config(picked.prepSeconds).totalSeconds,
                    )
                } else {
                    it
                }
            }
            state.copy(
                minutes = picked.minutes,
                strength = picked.strength,
                picks = picked.picks,
                upNext = upNext,
                taxed = taxed,
                easier = easier,
            )
        }
            .runningReduce { before, now -> now.keepingListsOf(before) }
            .flowOn(computation)
            .stateIn(viewModelScope, SharingStarted.Eagerly, HomeUiState.Loading)

    init {
        // This page is alive under Set up: a length answered there is what it shows on the way back, whatever
        // was picked by hand before.
        viewModelScope.launch {
            session.drop(1).collect {
                picked.value = null
                savedState.remove<Int>(KEY_MINUTES)
            }
        }
    }

    /** Picks the length, one of [PICK_MINUTES], that the presets offered fit. */
    fun setMinutes(length: Int) {
        if (length !in PICK_MINUTES) return
        picked.value = length
        savedState[KEY_MINUTES] = length
    }

    /** Puts [name]'s [config] on the Timer, for the workout about to start. */
    fun putOnTimer(name: String, config: IntervalConfig) {
        presetStore.applyPreset(Preset(name, config))
    }

    /**
     * Keeps [setup] as the sparring timer's own, for the next BJJ day, and puts its rounds on the Timer for the
     * workout about to start: they run as sparring, by their activity.
     */
    fun startSparring(setup: SparringSetup) {
        val valid = setup.valid()
        settingsStore.updateAppSettings { it.copy(sparring = valid) }
        presetStore.applyPreset(Preset(matRoundsIntervals.name, valid.config))
    }

    /** Puts [preset] on the Timer, for the workout about to start: a pick's, which keeps its id. */
    fun putOnTimer(preset: Preset) {
        presetStore.applyPreset(preset)
    }

    /** Plans [workout] every week on [weekdays], from a look before Start's Plan for later. */
    fun planWeekly(workout: PlanWorkout, weekdays: Set<Int>) {
        planStore.planWeekly(workout, weekdays)
    }

    /** Plans [workout] once, on [epochDay]. */
    fun planOnce(workout: PlanWorkout, epochDay: Long) {
        planStore.planOnce(workout, epochDay)
    }

    /**
     * Starts the next day of [program], or a free session with none, for the Lifting page about to open; [easier]
     * with its plan eased, as Lift offers on a taxed day.
     */
    fun startLift(program: ProgramKey?, easier: Boolean = false) {
        lift.startSession(program)
        // After the start, on the same writer: the plan eased is the session's just begun.
        if (easier) readiness.useEasier()
    }

    /** Logs a day of [sport] today. Returns the day it went on, for Undo to take off ([unlogSport]). */
    fun logSport(sport: Sport): Long {
        val today = timestamps.dayNumber(clock.nowMillis())
        historyStore.logSport(sport, today)
        return today
    }

    fun unlogSport(sport: Sport, epochDay: Long) {
        historyStore.unlogSport(sport, epochDay)
    }

    /** Puts the First week card away, for good. */
    fun hideFirstWeek() {
        settingsStore.updateAppSettings { it.copy(firstWeek = false) }
    }

    /**
     * Backs the log up from the ask on Today: the export file offered to share or save, which marks it backed up
     * and so takes the card away. One that can't be written is logged, and the card stays.
     */
    fun backUp() {
        viewModelScope.launch {
            catchingFailures(onFailure = { e -> log.e(e) { "Couldn't back up" } }) { backups.backUp() }
        }
    }

    /** Puts the ask to back up off for another month. */
    fun backUpLater() = backups.notNow()

    /** The app's locale, as a language tag: the days are named again when it changes. */
    fun setLocale(languageTag: String) {
        locale.value = languageTag
    }

    /** Opens the move sheet on today's plan [planId], "Not today", or closes it with null. */
    fun openMove(planId: Long?) {
        moving.value = planId
        savedState[KEY_MOVING] = planId
    }

    /**
     * Moves the move sheet's plan off today to [toDay] and closes the sheet, handing back what Undo
     * ([unmovePlanned]) needs; null when the plan was gone already.
     */
    fun movePlanned(toDay: Long): PlanMove? {
        val planId = moving.value
        openMove(null)
        val plan = planStore.planned.value.firstOrNull { it.id == planId } ?: return null
        val today = timestamps.dayNumber(clock.nowMillis())
        planStore.movePlanned(plan, today, toDay)
        return PlanMove(plan, today, toDay)
    }

    fun unmovePlanned(move: PlanMove) {
        planStore.unmovePlanned(move.plan, move.fromDay, move.toDay)
    }

    /**
     * "Not today" on the followed program's day with no session on Lift planned: puts it off to tomorrow. Returns
     * its Undo, which puts back the day put off before.
     */
    fun putOffProgramDay(): () -> Unit {
        val before = settingsStore.appSettings.value.programPutOffDay
        val today = timestamps.dayNumber(clock.nowMillis())
        settingsStore.updateAppSettings { it.copy(programPutOffDay = today) }
        return { settingsStore.updateAppSettings { it.copy(programPutOffDay = before) } }
    }

    private fun buildState(
        history: List<HistoryEntry>,
        sports: List<LoggedSport>,
        lifting: Lifting,
        planned: List<PlannedWorkout>,
        app: AppSettings,
        names: WorkoutNames,
        moving: Long?,
    ): HomeUiState {
        val today = timestamps.dayNumber(clock.nowMillis())
        val log = TrainingLog(history, planned, today, lifting.sessions.asLiftWorkouts(), sports, timestamps::dayNumber)
        val week = log.week()
        val goal = app.weeklyGoal
        val upNext = timestamps.upNext(log, planned, lifting, today, app.programPutOffDay)
        val done = log.day(today).doneSteps(names::of)
        // Today's block is ticked once the day's steps are, as its card has them: a warm-up done leaves it planned.
        val open = todayPlan(todayAgenda(upNext), done).steps.isNotEmpty()
        return HomeUiState(
            week = week.map { timestamps.dayCell(it) }.withProgramDay(upNext).map { cell ->
                if (cell.today && open && cell.state == DayState.Done) cell.copy(state = DayState.Planned) else cell
            },
            weekGoal = WeekGoal(
                count = week.count { it.count > 0 },
                lifts = week.sumOf { it.liftWorkouts.size },
                goal = goal,
                streak = goal?.let(log::streak),
                sports = week.sumOf { it.sports.size },
                mobility = week.sumOf { it.mobility },
                intervals = week.sumOf { it.conditioning },
            ),
            upNext = upNext,
            sparring = app.sparring ?: SparringSetup(),
            hasPlans = planned.isNotEmpty() || lifting.programDay != null,
            done = done,
            firstWeek = if (app.firstWeek) {
                firstWeek(planned, lifting.programDay != null, history, lifting.sessions.isNotEmpty(), sports)
            } else {
                null
            },
            moveSheet = planned.firstOrNull { it.id == moving }?.let { moveSheet(it, today, today, log) },
            backupDue = backupDue(
                app.lastBackupEpochMillis,
                app.backupAskedEpochMillis,
                history.map { it.finishedAtEpochMillis } + sports.map { it.loggedAtEpochMillis } +
                    lifting.sessions.mapNotNull { it.finishedAtEpochMillis },
                clock.nowMillis(),
            ),
        )
    }
}

/** What the minutes picked come to: the strength that fits, the presets and flow, and the Timer's get-ready. */
private data class Picked(
    val minutes: Int,
    val strength: StrengthPick?,
    val picks: List<QuickPick>,
    val prepSeconds: Int,
)

/**
 * This state with each of [before]'s lists in place of its own where they are equal: a length picked rebuilds the
 * picks, and the week and what is up next reach the screen as the instances it had, which a screen comparing them
 * by instance (iOS, where the compiler takes them as unstable) skips.
 */
private fun HomeUiState.keepingListsOf(before: HomeUiState) = copy(
    week = week.keptFrom(before.week),
    upNext = upNext.keptFrom(before.upNext),
    done = done.keptFrom(before.done),
    picks = picks.keptFrom(before.picks),
)
