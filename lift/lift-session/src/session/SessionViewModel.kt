package dev.justinsmith.lift.session

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.justinsmith.interval.platform.DEFAULT_MAX_BPM
import dev.justinsmith.interval.platform.HeartRateSampler
import dev.justinsmith.interval.platform.LiveHeartRate
import dev.justinsmith.interval.platform.NoLiveHeartRate
import dev.justinsmith.interval.platform.NoTones
import dev.justinsmith.interval.platform.TimestampFormatter
import dev.justinsmith.interval.platform.TonePlayer
import dev.justinsmith.interval.platform.ToneSynth
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.platform.WhileShown
import dev.justinsmith.interval.platform.ZoneTracker
import dev.justinsmith.interval.platform.ZoneTransition
import dev.justinsmith.lift.data.ExerciseFilterStore
import dev.justinsmith.lift.data.ExerciseStore
import dev.justinsmith.lift.data.GearStore
import dev.justinsmith.lift.data.IntervalActivity
import dev.justinsmith.lift.data.ProgramStore
import dev.justinsmith.lift.data.SessionStore
import dev.justinsmith.lift.data.SetStore
import dev.justinsmith.lift.data.snatchSets
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.RestClock
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.domain.densityBest
import dev.justinsmith.lift.domain.firstAtBell
import dev.justinsmith.lift.domain.offeredBands
import dev.justinsmith.lift.domain.other
import dev.justinsmith.lift.domain.sets
import dev.justinsmith.lift.domain.shippedPrograms
import dev.justinsmith.lift.domain.standardBells
import dev.justinsmith.lift.domain.standardDumbbells
import dev.justinsmith.lift.domain.testOf
import dev.justinsmith.lift.library.ExerciseDetailUiState
import dev.justinsmith.lift.library.exerciseDetail
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * The session in progress, which whatever opens its page has started ([SessionStore.startSession]): it logs sets (from
 * the plan, the sheet, an EMOM or a density block), and finishes or discards it, and starts none itself. Its parts are
 * its own: the sheet's [draft], today's [plan] and the [summary]; its rest, EMOM and hold are the process's [timers],
 * which it starts and stops and shows. Its state follows what is stored as it changes, the sets before this session
 * flattened on [computation]; [tickMillis] is how often the session's own clocks (its time, the time since the last
 * set) move.
 */
@Suppress("detekt.TooManyFunctions") // One for each thing the session's page asks of it.
class SessionViewModel(
    private val sessionStore: SessionStore,
    private val setStore: SetStore,
    private val gearStore: GearStore,
    private val programStore: ProgramStore,
    private val exerciseStore: ExerciseStore,
    private val filters: ExerciseFilterStore,
    val plan: TodayPlanEditor,
    val summary: FinishSession,
    val easierDay: EasierDay,
    private val timers: SessionTimers,
    private val intervals: IntervalActivity,
    timestamps: TimestampFormatter,
    private val clock: WallClock,
    private val savedState: SavedStateHandle = SavedStateHandle(),
    private val liveHeartRate: LiveHeartRate = NoLiveHeartRate,
    private val tones: TonePlayer = NoTones,
    tickMillis: Long = TICK_MILLIS,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    private val sampler = HeartRateSampler()

    /** The session's heart rate so far, a sample every five seconds from its start, for the card's line. */
    private val liveSamples = MutableStateFlow<List<Int>>(emptyList())
    private var zoneTracker = zoneTracker()

    /** A tracker of the zones as Settings has them now: by the max, and by the resting rate when one is set. */
    private fun zoneTracker() = ZoneTracker(
        maxBpm = intervals.maxHeartRate.value ?: DEFAULT_MAX_BPM,
        restingBpm = intervals.restingHeartRate.value,
    )

    /**
     * The sets of the sessions finished before this one, as they are stored, not as when it opened: flattened off the
     * main thread, as the sessions change, the first time on the caller.
     */
    private val before: StateFlow<Before> = sessionStore.sessions.map(Before::of).flowOn(computation)
        .stateIn(viewModelScope, SharingStarted.Eagerly, Before.of(sessionStore.sessions.value))

    /**
     * Whether the page came back from a killed process with no session behind it: the one it showed was finished
     * or dropped before the process went, so there is nothing here to go on with, and the page closes. Never
     * true of a page just opened, whose session may still be on its way to the store.
     */
    val sessionGone: Boolean = savedState.openedBefore() && sessionStore.active.value == null

    /** Whether the page is opening for the first time, not coming back from a killed process: it may speak at once. */
    private val openedFresh: Boolean = !savedState.openedBefore()

    /** The Log sheet's draft, and a set logged opened on it to change. */
    val draft = SetDraftEditor {
        DraftContext(
            bells = gearStore.bells.value.ifEmpty { standardBells },
            bar = gearStore.bar.value,
            bands = offeredBands(gearStore.bands.value),
            history = before.value.oldestFirst + sessionStore.active.value?.sets.orEmpty(),
            logged = sessionStore.active.value?.sets.orEmpty(),
            made = exerciseStore.customExercises.value,
            unit = intervals.weightUnit.value,
            dumbbells = gearStore.dumbbells.value,
        )
    }.apply {
        // A session resumed goes on where it left off: the sheet as it was, if a killed process left it half set,
        // else its last set, the other side for a one-sided lift.
        start(
            owned = gearStore.bells.value,
            restored = savedState.restoredDraft(exerciseStore.customExercises.value, gearStore.bands.value),
            last = sessionStore.active.value?.sets?.lastOrNull(),
        )
    }

    /** Whether a rest has started since this session opened here: it asks to show notifications from then on. */
    private val rested = MutableStateFlow(false)

    /** The exercise whose page is open, by its key. */
    private val opened = MutableStateFlow<String?>(null)

    private val detail: Flow<ExerciseDetailUiState?> =
        combine(opened, sessionStore.sessions, exerciseStore.customExercises, intervals.workouts) {
                key,
                sessions,
                made,
                workouts,
            ->
            key?.let { Exercise.parse(it, made) }?.let { exerciseDetail(it, sessions, timestamps, workouts.snatchSets) }
        }

    // The records and the lifts done lately scan every set ever logged: worked out again as a set is logged, not
    // at each tap on the sheet.
    private val logged: Flow<Logged> =
        combine(before, sessionStore.active, exerciseStore.customExercises, Logged::of)

    private val inputs: Flow<Inputs> = combine(
        combine(logged, programStore.programDay, programStore.customPrograms, ::Triple),
        combine(gearStore.bells, gearStore.bands, gearStore.bar, setStore.restSeconds, gearStore.dumbbells, ::Gear),
        combine(combine(draft.draft, plan.nextCount, ::Pair), draft.editing, summary.finished, ::Triple),
        timers.state.map { Triple(it.emom, it.hold, it.density) }.distinctUntilChanged(),
        filters.filters,
    ) { (logged, day, custom), gear, (counts, editing, finished), runs, narrowed ->
        val (draft, nextCount) = counts
        Inputs(logged, day, shippedPrograms + custom, gear, draft, editing, finished, runs, narrowed, nextCount)
    }

    // On the main thread, so a tap on the sheet shows at once: what scans the history is worked out apart, above.
    val state: StateFlow<SessionUiState> =
        combine(inputs.map(Inputs::state), detail, rested, easierDay.offer, intervals.maxHeartRate) {
                state,
                page,
                rested,
                easier,
                max,
            ->
            // The summary's zones follow the max heart rate set in Settings, as the session's own do.
            val finished = state.finished?.copy(maxHeartRate = max ?: DEFAULT_MAX_BPM)
            state.copy(detail = page, asksToShowNotifications = rested, easier = easier, finished = finished)
        }.stateIn(viewModelScope, SharingStarted.Eagerly, inputsNow.state())

    /**
     * The set coming, as the timers hear of it: with its bell when it is a ballistic lift's first at a new one, by
     * every set before it, this session's and 15:15's snatches too.
     */
    private val comingSet: Flow<ComingSet?> = combine(
        state.map { it.setComing }.distinctUntilChanged(),
        before,
        sessionStore.active,
        intervals.workouts,
        gearStore.bells,
    ) { coming, before, active, workouts, owned ->
        coming?.let { (exercise, load) ->
            val history = before.oldestFirst + active?.sets.orEmpty() + workouts.snatchSets.sets
            val bell = (load as? Load.Sized)?.takeIf {
                val sizes = when (it) {
                    is Load.Bell -> owned.ifEmpty { standardBells }
                    is Load.Dumbbell -> gearStore.dumbbells.value.ifEmpty { standardDumbbells }
                }
                exercise.firstAtBell(it, sizes, history)
            }
            ComingSet(exercise, bell)
        }
    }.distinctUntilChanged()

    /** The wall clock, once a tick, for the session's own clocks: they move with no timer running. */
    private val ticks = flow {
        while (true) {
            emit(clock.nowMillis())
            delay(tickMillis)
        }
    }.shareIn(viewModelScope, SharingStarted.WhileSubscribed(), replay = 1)

    /**
     * The clocks, read at each tick of the session's own and of its timers, plus live heart rate. Only while the page
     * collects them ([WhileShown]): locked, the timers go on in [SessionTimers] and [ticks] stops.
     */
    val clocks: StateFlow<SessionClocks> =
        combine(
            sessionStore.active,
            ticks,
            timers.state,
            combine(
                liveHeartRate.reading,
                intervals.maxHeartRate,
                liveSamples,
                intervals.restingHeartRate,
                ::HeartNow,
            ),
        ) { session, now, timing, heart -> clocksAt(session, now, timing, heart) }
            .distinctUntilChanged()
            .stateIn(viewModelScope, WhileShown, SessionClocks())

    /** What is up next on today's plan as things stand now, not as last drawn; null in a free session. */
    private val upNextNow: UpNext?
        get() = plan.next(sessionStore.active.value, before.value.oldestFirst, draft.draft.value)

    init {
        savedState.markOpened()
        // The timer a killed process left running goes on, read once: the session re-emits at each write of it.
        // Here, not as the timers are made, as only a screen on show may start Android's foreground service:
        // the process can come up behind a receiver or a service, where starting it would throw.
        sessionStore.active.value?.timer?.let(timers::restore)
        // The draft for a new set is kept, not one of a set being changed: the last kept is the new set's.
        viewModelScope.launch {
            draft.draft.collect { if (draft.editing.value == null) savedState.keep(it) }
        }
        // From the first rest on: rested once, the screen asks once.
        viewModelScope.launch {
            timers.state.collect { if (it.rest != null) rested.value = true }
        }
        // A hold the timers logged goes on with the other side, as a set logged here does.
        viewModelScope.launch {
            timers.heldSets.collect(draft::logged)
        }
        // The timers say the set coming in a rest's last seconds, the plan's next or the Next set card's, or a safety
        // line due in its place. A session opening fresh, before its first set, says the one due at once: a program
        // day's on its first set, a free one's only on a taxed day, since its card's lift may not be the one done.
        viewModelScope.launch {
            var opening = openedFresh
            // The session landing is an input of its own: on a device it reaches the store after the page opens,
            // and the set coming may read the same before and after.
            combine(
                comingSet,
                easierDay.taxed.distinctUntilChanged(),
                sessionStore.active.map { it != null }.distinctUntilChanged(),
                ::Triple,
            ).collect { (coming, taxed, _) ->
                timers.upNext(coming)
                timers.taxed(taxed)
                val active = sessionStore.active.value
                if (opening && active != null) {
                    opening = false
                    if (active.sets.isEmpty()) timers.opened(grooving = !state.value.free)
                }
            }
        }
        // Reps stepped on the card are for the set they were stepped on: one logged, or taken back, ends them.
        viewModelScope.launch {
            sessionStore.active.map { it?.sets?.size }.distinctUntilChanged().drop(1).collect { plan.clearNextCount() }
        }
        // An exercise added from the sheet's search is the one the sheet goes on with.
        viewModelScope.launch {
            exerciseStore.customExercises.collect(draft::exercisesChanged)
        }
        // The heart rate is held live only while there is a session to read it for: the stream is the workout's
        // too, and a page come back with no session behind it asks for none.
        viewModelScope.launch {
            sessionStore.active.map { it?.startedAtEpochMillis }.distinctUntilChanged().collect { startedAt ->
                if (startedAt == null) {
                    liveHeartRate.stop(this@SessionViewModel)
                } else {
                    // Sampled from the session's own start, so a sample's place says when in it it was, and going
                    // on from what the session kept: a page opened again in a process the last one's kill left.
                    sampler.restore(startedAt, sessionStore.active.value?.heartRateSamples.orEmpty())
                    liveSamples.value = sampler.samples()
                    liveHeartRate.start(this@SessionViewModel)
                }
            }
        }
        // The zones follow the max and resting heart rates set in Settings, as the interval workout's do.
        viewModelScope.launch {
            combine(intervals.maxHeartRate, intervals.restingHeartRate, ::Pair).drop(1)
                .collect { zoneTracker = zoneTracker() }
        }
        viewModelScope.launch { liveHeartRate.readings.collect(::onHeartRate) }
    }

    /** Keeps a reading taken in the session, and chimes a change of zone while the alerts are on. */
    private fun onHeartRate(bpm: Int) {
        if (sessionStore.active.value == null) return
        val now = clock.nowMillis()
        sampler.add(bpm, now)
        // The card's line takes a sample as each begins: every five seconds, not every reading. Every half minute
        // the session keeps them, so a process killed in it loses at most that much of the trace.
        if (sampler.size != liveSamples.value.size) {
            val kept = liveSamples.value
            liveSamples.value = sampler.samples()
            if (kept.size / SAMPLES_KEPT_EVERY != sampler.size / SAMPLES_KEPT_EVERY) {
                setStore.saveLiveSamples(kept)
            }
        }
        val tone = when (zoneTracker.record(bpm, now)) {
            ZoneTransition.EnteredHigh -> ToneSynth.zoneUp
            ZoneTransition.EnteredRecovery -> ToneSynth.zoneDown
            null -> return
        }
        if (intervals.heartRateAlerts.value) tones.play(tone)
    }

    override fun onCleared() {
        liveHeartRate.stop(this)
        // The page can close with the session going on (Leave, or the process is ending it): what was read since
        // the last half minute's keep is kept too. A session finished or dropped by now takes none.
        if (sampler.hasReadings) setStore.saveLiveSamples(sampler.samples())
        super.onCleared()
    }

    /** Logs [set], by default the sheet's: a hold for [seconds], fewer when a timed one is stopped early. */
    fun logSet(set: SetDraft = draft.draft.value, seconds: Int = set.seconds) {
        // The plan's next set, when this is it: its rest, or a superset's straight on. Any other rests Lift's.
        val then = afterSet(set.exercise)
        if (then == AfterSet.StraightOn) timers.goStraightOn()
        setStore.logSet(
            set.exercise,
            set.load,
            if (set.held) 0 else set.reps,
            set.side,
            seconds = seconds.takeIf { set.held },
            warmUp = set.warmUp,
        )
        draft.logged(set)
        if (then is AfterSet.Rest) timers.startRest(then.seconds ?: setStore.restSeconds.value, after = set.exercise)
    }

    /**
     * What follows a set of [exercise] logged now: when it is the plan's next set, going straight on as a superset
     * does, the short rest a superset takes between its blocks, or the rest its block keeps; else the rest set on
     * Lift.
     */
    private fun afterSet(exercise: Exercise): AfterSet {
        val planned = upNextNow?.takeIf { it.set.exercise.key == exercise.key } ?: return AfterSet.Rest()
        val switch = planned.switchRest?.takeIf { planned.toPartner }
        return when {
            switch != null -> AfterSet.Rest(switch)
            planned.straightOn -> AfterSet.StraightOn
            else -> AfterSet.Rest(planned.set.rest)
        }
    }

    /** Logs the plan's next set as its card has it, with its suggested load: a hold for its seconds. */
    fun logNext() {
        val next = upNextNow ?: return
        val set = next.set
        val then = afterSet(set.exercise)
        if (then == AfterSet.StraightOn) timers.goStraightOn()
        setStore.logSet(
            set.exercise,
            next.load,
            if (set.held) 0 else set.reps,
            set.side,
            seconds = set.reps.takeIf { set.held },
        )
        if (then is AfterSet.Rest) timers.startRest(then.seconds ?: setStore.restSeconds.value, after = set.exercise)
    }

    /** Saves the set being changed as the sheet's draft now has it. */
    fun saveEdit() {
        draft.takeEdit()?.let(setStore::updateSet)
    }

    /**
     * Makes rests a [step] (−1 or +1) of [RestClock.STEP_SECONDS] shorter or longer: the one running, if one is,
     * and every one after.
     */
    fun stepRest(step: Int) {
        val seconds = (setStore.restSeconds.value + step * RestClock.STEP_SECONDS)
            .coerceIn(RestClock.MIN_SECONDS, RestClock.MAX_SECONDS)
        setStore.setRestSeconds(seconds)
        timers.adjustRest(seconds)
    }

    /** Steps the next set's load one [step] (−1 or +1), for the rest of its block today: see [TodayPlanEditor]. */
    fun stepNextLoad(step: Int) {
        plan.stepNextLoad(step, before.value.oldestFirst, draft.draft.value, intervals.weightUnit.value)
    }

    /** Steps the next set's reps (a hold's seconds) one [step] (−1 or +1), for that set alone. */
    fun stepNextCount(step: Int) {
        upNextNow?.let { plan.stepNextCount(step, it) }
    }

    /**
     * The Log sheet opening: on a program day it starts on the set up next, as planned, unless it was opened on
     * that same set before and may have been changed since.
     */
    fun openLogSheet() {
        upNextNow?.let(draft::openOn)
    }

    /** Opens the page of the exercise [key] names, or closes the one open with null. */
    fun openExercise(key: String?) {
        opened.value = key
    }

    /**
     * Starts the plan's next block on its clock: an EMOM for its minutes, or rounds in a time cap against the
     * block's best. Nothing when the next set is neither, or a hold.
     */
    fun startPlannedClock() {
        val next = upNextNow?.takeUnless { it.set.held } ?: return
        val set = next.set
        val side = set.side ?: Side.Left
        val emom = next.emomMinutes
        if (emom != null) {
            timers.startEmom(set.exercise, next.load, set.reps, emom, side)
        } else {
            val minutes = next.densityMinutes ?: return
            val day = state.value.programDay
            val best = day?.today?.blocks?.getOrNull(next.block)?.let {
                densityBest(it.block, day.program, sessionStore.sessions.value)
            }
            timers.startDensity(set.exercise, next.load, set.reps, minutes, side, best)
        }
    }

    /**
     * Logs the EMOM the plan's next set opens as done without its clock: each of its minutes' sets as planned, with
     * its suggested load, a one-sided lift's sides taken in turn as the clock takes them. No rest follows: an EMOM's
     * rest is its minute. For an EMOM done with the clock off, or run on it without Set done tapped.
     */
    fun logPlannedEmom() {
        val next = upNextNow?.takeUnless { it.set.held } ?: return
        val minutes = next.emomMinutes ?: return
        val set = next.set
        val run = EmomRun(set.exercise, next.load, set.reps, minutes, set.side ?: Side.Left, startedAtMillis = 0)
        for (minute in 1..minutes) setStore.logSet(set.exercise, next.load, set.reps, run.sideOf(minute))
    }

    /**
     * Logs [reps] as the round a test's cap cut short ([partRoundOf]): of its lift, at the load of the last round
     * and on the side the next would have been. Nothing unless they are fewer than a round.
     */
    fun logPartRound(reps: Int) {
        val current = state.value
        val round = current.partRoundOf ?: return
        if (reps !in 1 until round) return
        val exercise = testOf(current.programDay?.program?.key)?.exercise ?: return
        val last = current.session?.sets?.lastOrNull { it.exercise.key == exercise.key } ?: return
        setStore.logSet(exercise, last.load, reps, last.side?.other)
    }

    /** Starts timing the plan's next set when it is a hold, putting it on the sheet first. */
    fun startPlannedHold() {
        val next = upNextNow?.takeIf { it.set.held } ?: return
        draft.openOn(next, again = true)
        timers.startHold(draft.draft.value, afterSet(next.set.exercise))
    }

    /** Starts an EMOM of the sheet's lift, load and reps for its minutes. */
    fun startDraftEmom() {
        val d = draft.draft.value
        if (d.held) return
        timers.startEmom(d.exercise, d.load, d.reps, d.minutes, d.side)
    }

    /** Starts timing the sheet's hold: the other side of the one just done, if that is on offer. */
    fun startHold() {
        val set = draft.draft.value
        timers.startHold(set, afterSet(set.exercise))
    }

    /** Leaves the session for later: its timers stop, its sets stay. */
    fun leave() {
        timers.stopAll()
        liveHeartRate.stop(this)
    }

    /**
     * Reads the finished session's heart rate for the summary, as it comes into view: each time, until one is found,
     * as a watch may sync after the session ends. Nothing before it is finished.
     */
    fun readHeartRate() {
        viewModelScope.launch { summary.readHeartRate() }
    }

    /**
     * Finishes the session for the [summary], as [title] (and [healthTitle] in the health store): see
     * [FinishSession.finish]. Its timers stop either way. True when it was saved, and the summary follows.
     */
    fun finish(title: String, healthTitle: String? = null): Boolean {
        timers.stopAll()
        liveHeartRate.stop(this)
        return summary.finish(title, healthTitle, sampler.summary(), sampler.samples().takeIf { it.isNotEmpty() })
    }

    fun discard() {
        timers.stopAll()
        liveHeartRate.stop(this)
        sessionStore.discardSession()
    }

    /** What the state is worked out from, as stored now: the first state's. */
    private val inputsNow: Inputs
        get() = Inputs(
            Logged.of(before.value, sessionStore.active.value, exerciseStore.customExercises.value),
            programStore.programDay.value,
            programStore.programs,
            Gear(
                gearStore.bells.value,
                gearStore.bands.value,
                gearStore.bar.value,
                setStore.restSeconds.value,
                gearStore.dumbbells.value,
            ),
            draft.draft.value,
            draft.editing.value,
            summary.finished.value,
            timers.state.value.let { Triple(it.emom, it.hold, it.density) },
            filters.filters.value,
            plan.nextCount.value,
        )

    private companion object {
        const val TICK_MILLIS = 250L

        /** The live samples are kept on the session every six of them, half a minute of five-second ones. */
        const val SAMPLES_KEPT_EVERY = 6
    }
}
