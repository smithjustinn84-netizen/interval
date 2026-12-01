package dev.justinsmith.lift.session

import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.lift.data.SetStore
import dev.justinsmith.lift.domain.DensityClock
import dev.justinsmith.lift.domain.DensityState
import dev.justinsmith.lift.domain.EmomClock
import dev.justinsmith.lift.domain.EmomState
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.HoldPhase
import dev.justinsmith.lift.domain.HoldState
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.RestState
import dev.justinsmith.lift.domain.SafetyLine
import dev.justinsmith.lift.domain.SavedTimer
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.platform.ActiveTimers
import dev.justinsmith.lift.platform.Beeper
import dev.justinsmith.lift.platform.Coaching
import dev.justinsmith.lift.platform.LiftVoice
import dev.justinsmith.lift.platform.SessionKeepAlive
import dev.justinsmith.lift.platform.TimerRun
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.time.TimeSource

/**
 * The two clocks a run of the session's timers reads: [now], monotonic time from [timeSource] (counting through the
 * device's sleep, and deaf to a change of the wall clock), which times it, and [epochNow], the [wall] clock, which
 * tells the platform when it ends.
 */
class RunClock(private val wall: WallClock, timeSource: TimeSource.WithComparableMarks) {
    private val origin = timeSource.markNow()

    /** Milliseconds since this clock was made. */
    fun now(): Long = origin.elapsedNow().inWholeMilliseconds

    fun epochNow(): Long = wall.nowMillis()
}

/**
 * The set a rest leads to: its lift, and the bell when it is the lift's first at a new one
 * ([dev.justinsmith.lift.domain.firstAtBell]).
 */
data class ComingSet(val exercise: Exercise, val newBell: Load.Sized? = null)

/**
 * The session's timers at one tick: [now] on the [RunClock], and the rest, EMOM, hold and density block, any of
 * which may run.
 */
data class TimerState(
    val now: Long = 0L,
    val rest: RestRun? = null,
    val emom: EmomRun? = null,
    val hold: HoldTiming = HoldTiming(),
    val density: DensityRun? = null,
) {
    val restState: RestState? get() = rest?.let { it.clock.at(now - it.startedAtMillis) }
    val emomState: EmomState? get() = emom?.let { EmomClock(it.minutes).at(now - it.startedAtMillis, it.done) }
    val holdState: HoldState? get() = hold.run?.let { it.clock.at(now - it.startedAtMillis) }
    val densityState: DensityState?
        get() = density?.let { DensityClock(it.minutes).at(now - it.startedAtMillis, it.rounds) }
}

/**
 * The session's timers: the rest after a set, an EMOM, a hold and a density block, one at a time. They live as long as
 * the process, not the session's screen, so they keep time, beep and log while the app is off screen; the platform
 * keeps the run going there ([keepAlive]). While a run goes they tick every [TICK_MILLIS] in [scope], on the main
 * thread, where the screen's actions on them run too; with none going nothing ticks.
 *
 * An EMOM's sets, a density block's rounds and a hold are logged here as they are done, a hold then resting as a set
 * logged does; the screen hears of a hold logged through [heldSets]. The session ends them ([stopAll]) as it finishes,
 * is discarded or is left, and Android's keep-alive as the app is swiped away.
 *
 * The run going is kept on the session in progress at each change of course ([SetStore.saveTimer]), so a
 * process killed in it can go on with it: the session's screen [restore]s it, timed by the wall clock.
 *
 * They speak through [voice], never mid-rep: an EMOM minute's count-in says one of the lift's cues, a rest's last
 * seconds the set-up of the lift coming ([upNext], which the session's screen keeps current), and the rest after a
 * set of a ballistic or hinge lift one fault it is prone to, once, taken round set by set. A safety line due takes
 * a set-up cue's place, since a line cut short by the next says neither: "Groove five light first" before the coming
 * set when it is a ballistic lift's first at a new bell, once for each lift and bell, then "Stop a rep early" once
 * a session on a taxed day ([taxed]). A session opening says the one due at once ([opened]).
 */
@Suppress("detekt.TooManyFunctions") // A control for each thing the screen does to a timer, and the voice's two.
class SessionTimers(
    private val setStore: SetStore,
    clock: WallClock,
    timeSource: TimeSource.WithComparableMarks,
    beeper: Beeper,
    private val keepAlive: SessionKeepAlive,
    private val voice: LiftVoice,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
) : ActiveTimers {
    private val time = RunClock(clock, timeSource)

    /** The set coming after this rest, as the session's screen last said; null with none known. */
    private var next: ComingSet? = null

    /** Whether a superset's A1 was just logged, going straight on: the set coming next hears its set-up at once. */
    private var straightOn = false

    /** How many faults each lift has had said, by its key, so the next set hears the next. */
    private val faultsSaid = mutableMapOf<String, Int>()

    /** Whether today is a taxed day, as the session's screen last said. */
    private var taxedDay = false

    /** The lifts and bells told to groove light first this session, so each is told once. */
    private val grooved = mutableSetOf<Pair<String, Load.Sized>>()
    private var stopEarlySaid = false

    /** What the timers say: a set-up cue gives way to a safety line due. */
    private val coach = LiftVoice { line -> voice.say(if (line is Coaching.Cue) safetyDue() ?: line else line) }

    private val rest = RestTimer(time, beeper, coach) { next?.exercise }

    private val emom = EmomRunner(time, beeper, coach, ::nextFault) { run, minute ->
        setStore.logSet(run.exercise, run.load, run.reps, run.sideOf(minute))
    }

    private val density = DensityRunner(time, beeper, coach) { run, round ->
        setStore.logSet(run.exercise, run.load, run.reps, run.sideOf(round))
    }

    private val holds = HoldTimer(time, beeper) { set, seconds -> logHeld(set, seconds) }

    /** What follows the hold being timed once its clock logs it: as the plan has it, or Lift's rest. */
    private var afterHold: AfterSet = AfterSet.Rest()

    private val current = MutableStateFlow(TimerState())
    val state: StateFlow<TimerState> = current.asStateFlow()

    private val held = MutableSharedFlow<SetDraft>(extraBufferCapacity = 1)

    /** Each hold logged, as the sheet had it. */
    val heldSets: SharedFlow<SetDraft> = held.asSharedFlow()

    /** The run the platform keeps, so it hears of each change once. */
    private var kept: TimerRun? = null

    /** The run as the session keeps it, so it is written at each change of course rather than each tick. */
    private var saved: SavedTimer? = null
    private var ticking: Job? = null

    /**
     * Starts a rest of [seconds] from now, in place of any already running, after a set of [after]: one fault it is
     * prone to is said as the rest starts.
     */
    fun startRest(seconds: Int, after: Exercise? = null) {
        straightOn = false
        rest.start(seconds)
        after?.let { voice.say(nextFault(it)) }
        changed()
    }

    /**
     * The set coming after a rest, its lift's set-up said in its last seconds; null when none is known. Coming
     * straight on from a superset's A1 ([goStraightOn]), it is said now, or the safety line due in its place.
     */
    fun upNext(coming: ComingSet?) {
        next = coming
        if (straightOn) {
            straightOn = false
            coming?.let { coach.say(Coaching.Cue(it.exercise, 0)) }
        }
    }

    /**
     * A superset's A1 about to be logged, its A2 to follow with no rest: any rest running ends, and the set coming
     * next ([upNext]) hears its set-up as soon as it is known.
     */
    fun goStraightOn() {
        rest.skip()
        straightOn = true
        changed()
    }

    /** Whether today is a taxed day: a set-up cue gives way to "Stop a rep early" once while it is. */
    fun taxed(taxed: Boolean) {
        taxedDay = taxed
    }

    /**
     * A session opening before its first set: the safety line due, if one is, is said now; grooving light only when
     * [grooving], as the coming set is the program day's first rather than a free session's card.
     */
    fun opened(grooving: Boolean = true) {
        safetyDue(grooving)?.let(voice::say)
    }

    /** Makes the rest running [seconds] long, from when it started. */
    fun adjustRest(seconds: Int) {
        rest.adjust(seconds)
        changed()
    }

    fun skipRest() {
        rest.skip()
        changed()
    }

    /** Starts an EMOM, ending the rest: the keep-alive goes on from the one to the other. */
    fun startEmom(exercise: Exercise, load: Load, reps: Int, minutes: Int, firstSide: Side) {
        rest.skip()
        emom.start(exercise, load, reps, minutes, firstSide)
        changed()
    }

    /** Logs this minute's set: the EMOM rests out the minute. */
    fun emomSetDone() {
        emom.setDone()
        changed()
    }

    fun stopEmom() {
        emom.stop()
        changed()
    }

    /**
     * Starts a density block of [reps] a round capped at [minutes], ending the rest; [best] is the most rounds the
     * block has had before, to beat.
     */
    @Suppress("detekt.LongParameterList") // A block's own: its lift, load, reps and cap, a side and its best.
    fun startDensity(exercise: Exercise, load: Load, reps: Int, minutes: Int, firstSide: Side, best: Int?) {
        rest.skip()
        density.start(exercise, load, reps, minutes, firstSide, best)
        changed()
    }

    /** Logs a round of the density block, while its cap runs. */
    fun densityRoundDone() {
        density.roundDone()
        changed()
    }

    /** Ends the density block before its cap, keeping the rounds logged. */
    fun stopDensity() {
        density.stop()
        changed()
    }

    /**
     * Starts timing [set], ending the rest: the other side of the hold just done, if that is on offer. Once its clock
     * logs it, [then] follows: a rest, or straight on to the next set as a superset goes.
     */
    fun startHold(set: SetDraft, then: AfterSet = AfterSet.Rest()) {
        rest.skip()
        afterHold = then
        holds.start(set)
        changed()
    }

    /** Stops the hold early, logging the whole seconds held. */
    fun stopHold() {
        holds.stop()
        changed()
    }

    /** Stops the hold without logging it. */
    fun cancelHold() {
        holds.cancel()
        changed()
    }

    override fun stopAll() {
        emom.stop()
        density.stop()
        holds.cancel()
        rest.skip()
        next = null
        faultsSaid.clear()
        taxedDay = false
        grooved.clear()
        stopEarlySaid = false
        changed()
    }

    /**
     * Goes on with [timer], the one a process killed in the session left running, from where the wall clock says
     * it is now: the time away plays no cue. One already over is finished, never played out: it logs nothing and
     * beeps nothing, and the session keeps it no longer. Nothing while a run goes here already.
     */
    fun restore(timer: SavedTimer) {
        if (current.value.running != null) return
        val elapsed = (time.epochNow() - timer.startedAtEpochMillis).coerceAtLeast(0L)
        val startedAt = time.now() - elapsed
        saved = timer
        when (timer) {
            is SavedTimer.Rest -> RestRun(startedAt, timer.seconds, timer.startedAtEpochMillis)
                .takeUnless { it.clock.isDone(elapsed) }
                ?.let(rest::resume)

            is SavedTimer.Emom -> EmomRun(
                timer.exercise,
                timer.load,
                timer.reps,
                timer.minutes,
                timer.firstSide,
                startedAt,
                timer.done,
                timer.startedAtEpochMillis,
            )
                .takeUnless { EmomClock(it.minutes).isOver(elapsed) }
                ?.let(emom::resume)

            is SavedTimer.Hold -> HoldRun(timer.draft(), startedAt, timer.firstSide, timer.startedAtEpochMillis)
                .takeUnless { it.clock.at(elapsed).phase == HoldPhase.Done }
                ?.let(holds::resume)

            is SavedTimer.Density -> DensityRun(
                timer.exercise,
                timer.load,
                timer.reps,
                timer.minutes,
                timer.firstSide,
                startedAt,
                timer.rounds,
                timer.startedAtEpochMillis,
                timer.best,
            )
                .takeUnless { DensityClock(it.minutes).isOver(elapsed) }
                ?.let(density::resume)
        }
        changed()
    }

    /** The process is going: nothing ticks again. */
    fun close() = scope.cancel()

    private fun logHeld(set: SetDraft, seconds: Int) {
        val then = afterHold
        afterHold = AfterSet.Rest()
        if (then == AfterSet.StraightOn) {
            rest.skip()
            straightOn = true
        }
        setStore.logSet(set.exercise, set.load, 0, set.side, seconds = seconds, warmUp = set.warmUp)
        if (then is AfterSet.Rest) {
            straightOn = false
            rest.start(then.seconds ?: setStore.restSeconds.value)
        }
        held.tryEmit(set)
    }

    /**
     * The safety line due before the coming set, marked said: grooving light at a new bell first, then stopping a
     * rep early on a taxed day; null with neither due.
     */
    private fun safetyDue(grooving: Boolean = true): Coaching.Safety? {
        val coming = next ?: return null
        val bell = coming.newBell?.takeIf { grooving }
        return when {
            bell != null && grooved.add(coming.exercise.key to bell) ->
                Coaching.Safety(coming.exercise, SafetyLine.GrooveLight)

            taxedDay && !stopEarlySaid -> {
                stopEarlySaid = true
                Coaching.Safety(coming.exercise, SafetyLine.StopEarly)
            }

            else -> null
        }
    }

    /** The fault [exercise]'s next set hears, the one after the last said. */
    private fun nextFault(exercise: Exercise): Coaching.Fault {
        val index = faultsSaid[exercise.key] ?: 0
        faultsSaid[exercise.key] = index + 1
        return Coaching.Fault(exercise, index)
    }

    private fun tick() {
        val now = time.now()
        rest.tick(now)
        holds.tick(now)
        emom.tick(now)
        density.tick(now)
        changed()
    }

    /** Publishes where the timers stand, tells the platform of a run started or ended, and ticks while one goes. */
    private fun changed() {
        val now = TimerState(time.now(), rest.state.value, emom.state.value, holds.state.value, density.state.value)
        current.value = now
        val keep = now.keeping
        if (keep != saved) {
            saved = keep
            setStore.saveTimer(keep)
        }
        val run = now.running
        if (run != kept) {
            kept = run
            if (run == null) keepAlive.stop() else keepAlive.start(run)
        }
        if (run == null) {
            ticking?.cancel()
            ticking = null
        } else if (ticking?.isActive != true) {
            ticking = scope.launch {
                while (isActive) {
                    delay(TICK_MILLIS)
                    tick()
                }
            }
        }
    }

    companion object {
        const val TICK_MILLIS = 250L
        internal const val MILLIS_PER_SECOND = 1_000L
    }
}

/** The Log sheet's set this hold logs. */
private fun SavedTimer.Hold.draft() = SetDraft(
    exercise = exercise,
    bellKg = bellKg,
    side = side,
    double = double,
    addedKg = addedKg,
    barKg = barKg,
    seconds = seconds,
    band = band,
)

/** The run going, as the platform keeps it; at most one is. */
private val TimerState.running: TimerRun? get() = rest?.let {
    TimerRun.Rest(it.startedAtEpochMillis, it.startedAtEpochMillis + it.seconds * SessionTimers.MILLIS_PER_SECOND)
} ?: emom?.let {
    TimerRun.Emom(it.startedAtEpochMillis, it.minutes)
} ?: hold.run?.let {
    TimerRun.Hold(it.startedAtEpochMillis, it.set.seconds)
} ?: density?.let {
    TimerRun.Density(it.startedAtEpochMillis, it.minutes)
}

/** The run going, as the session keeps it. */
private val TimerState.keeping: SavedTimer? get() = rest?.let {
    SavedTimer.Rest(it.startedAtEpochMillis, it.seconds)
} ?: emom?.let {
    SavedTimer.Emom(
        it.startedAtEpochMillis,
        it.exercise,
        it.load,
        it.reps,
        it.minutes,
        it.firstSide,
        it.done,
    )
} ?: hold.run?.let {
    val set = it.set
    SavedTimer.Hold(
        it.startedAtEpochMillis,
        set.exercise,
        set.bellKg,
        set.addedKg,
        set.barKg,
        set.side,
        set.double,
        set.seconds,
        set.band,
        it.firstSide,
    )
} ?: density?.let {
    SavedTimer.Density(
        it.startedAtEpochMillis,
        it.exercise,
        it.load,
        it.reps,
        it.minutes,
        it.rounds,
        it.firstSide,
        it.best,
    )
}
