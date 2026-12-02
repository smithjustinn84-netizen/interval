package dev.justinsmith.interval.workout

import dev.justinsmith.interval.data.FlowStore
import dev.justinsmith.interval.data.PresetStore
import dev.justinsmith.interval.data.SettingsStore
import dev.justinsmith.interval.data.WorkoutProgressStore
import dev.justinsmith.interval.model.BodySettings
import dev.justinsmith.interval.model.PerceivedEffort
import dev.justinsmith.interval.model.SnatchCount
import dev.justinsmith.interval.platform.ActiveWorkout
import dev.justinsmith.interval.platform.BackgroundWorkout
import dev.justinsmith.interval.platform.Beep
import dev.justinsmith.interval.platform.CuePlayer
import dev.justinsmith.interval.platform.Haptic
import dev.justinsmith.interval.platform.HealthStore
import dev.justinsmith.interval.platform.HeartRateSampler
import dev.justinsmith.interval.platform.LiveHeartRate
import dev.justinsmith.interval.platform.LiveHeartRateState
import dev.justinsmith.interval.platform.NoLiveHeartRate
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.platform.WorkoutStatus
import dev.justinsmith.interval.platform.ZoneTracker
import dev.justinsmith.interval.platform.ZoneTransition
import dev.justinsmith.interval.platform.playCue
import dev.justinsmith.interval.timer.Cue
import dev.justinsmith.interval.timer.IntervalConfig
import dev.justinsmith.interval.timer.Phase
import dev.justinsmith.interval.timer.Step
import dev.justinsmith.interval.timer.UpcomingChange
import dev.justinsmith.interval.timer.WorkoutEngine
import dev.justinsmith.interval.timer.WorkoutState
import dev.justinsmith.interval.timer.alternateHands
import dev.justinsmith.interval.timer.isSparring
import dev.justinsmith.interval.timer.keyed
import dev.justinsmith.interval.timer.matching
import dev.justinsmith.interval.timer.stepAt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The running workout, owned by the process rather than by its screen: one at a time, from the moment the Workout
 * page opens it ([open]) until the page has gone for good ([leave]), through the screen being destroyed and built
 * again. The [ticker] feeds the engine the time gone, cues go to the [CuePlayer], and a finished workout goes to
 * the [recorder], which keeps it in History and hands it to the [HealthStore] with its course.
 *
 * Off screen it is kept going and in view by [background], which shows [status] and acts on it through
 * [ActiveWorkout]. Its course is saved in the [progressStore] at each change ([WorkoutRun.toProgress]), so a process
 * killed mid-workout picks it up where it had got to when the page opens it again, or shows the summary of what
 * ran, instead of starting again. Everything here runs on the main thread, the screen's actions and the
 * notification's alike.
 */
// One per control, and the summary's three: how it felt, its words for the health store, and the heart rate.
@Suppress("detekt.TooManyFunctions")
class WorkoutSession(
    private val settingsStore: SettingsStore,
    private val progressStore: WorkoutProgressStore,
    private val player: CuePlayer,
    private val clock: WallClock,
    private val background: BackgroundWorkout,
    private val recorder: WorkoutRecorder,
    private val ticker: WorkoutTicker,
    private val flowStore: FlowStore,
    private val presetStore: PresetStore,
    private val liveHeartRate: LiveHeartRate = NoLiveHeartRate,
) : ActiveWorkout {
    private val _state = MutableStateFlow<WorkoutRun?>(null)
    private val _status = MutableStateFlow<WorkoutStatus?>(null)
    private val heartRateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var heartRateJob: Job? = null
    private val sampler = HeartRateSampler()
    private var zoneTracker = ZoneTracker()

    /** Live heart-rate state from the paired sensor, for the workout screen. */
    val liveHeartRateState: StateFlow<LiveHeartRateState> get() = liveHeartRate.reading

    /** True between [BackgroundWorkout.start] and [BackgroundWorkout.stop]: while there is a workout to keep. */
    private var kept = false

    /** The workout held, null when none is; set, it is published, and shown off screen while it is kept. */
    private var run: WorkoutRun?
        get() = _state.value
        set(value) {
            _state.value = value
            if (kept && value != null) showStatus(value)
        }

    /** What [status] was last worked out from: the run as shown, a second at a time, as the screen's state is. */
    private var statusKey: ShownKey? = null

    private val tick: (Long) -> Unit = { elapsed -> run?.let { applyStep(WorkoutEngine.tick(it.engine, elapsed)) } }

    /** The workout held, as it stands; null when none is. */
    val state: StateFlow<WorkoutRun?> = _state.asStateFlow()

    override val status: StateFlow<WorkoutStatus?> = _status.asStateFlow()

    /**
     * The Workout page [id] is open: the workout it shows, if this is it already; else the one saved under [id]
     * picked up where it stood (a process killed under it); else a new one: the flow the route's [flow] names, after
     * the user's own get-ready countdown, or, with none, the Timer's configuration. A new one ends whatever workout
     * was held before.
     */
    fun open(id: Long, flow: String? = null) {
        if (run?.id == id) return
        val saved = progressStore.workoutProgress.value?.takeIf { it.id == id }
        leave()
        val settings = settingsStore.appSettings.value
        if (saved == null) {
            val onTimer = settingsStore.config.value
            val config = flowStore.flows.value.keyed(flow)?.config(onTimer.prepSeconds) ?: onTimer
            begin(id, config, settings.keepScreenOn, settings.body)
            return
        }
        run = WorkoutRun.restored(saved, settings.keepScreenOn, settings.body)
        // One that was running has run on since: the time away goes through the engine like one long tick, so it
        // is as far along as it would be, or over, with the one cue for where it landed. One that was paused, or
        // over, is shown as it was.
        if (saved.running) applyStep(WorkoutEngine.tick(saved.state, clock.nowMillis() - saved.atEpochMillis))
        val restored = run ?: return
        if (!restored.over) {
            hold(keep = true)
            startHeartRate(restored)
            if (restored.running) ticker.start(tick)
            checkpoint()
        }
    }

    override fun togglePause() {
        // Off screen (iOS's Live Activity) the ticker may not have ticked for minutes: pause where the clock says.
        ticker.catchUp()
        val current = run?.takeUnless { it.over } ?: return
        val now = clock.nowMillis()
        if (current.running) {
            ticker.stop()
            run = current.copy(running = false).turned(phase = null, now)
        } else {
            ticker.start(tick)
            run = current.copy(running = true).turned(current.engine.phase, now)
        }
        checkpoint()
    }

    /** Jumps to the next interval now. */
    fun skip() {
        val current = run?.takeUnless { it.over } ?: return
        applyStep(WorkoutEngine.advance(current.engine))
        checkpoint()
    }

    /** Restarts the interval, or goes to the one before; not in a time cap, whose rounds count from its start. */
    fun back() {
        val current = run?.takeUnless { it.over || it.engine.inCap } ?: return
        val back = WorkoutEngine.back(current.engine)
        // Never back into a cap, whose rounds are done: the interval under way starts again instead.
        val engine = if (back.inCap) current.engine.copy(remainingMillis = current.engine.phaseMillis) else back
        val moved = current.copy(engine = engine)
        run = if (moved.running) moved.turned(moved.engine.phase, clock.nowMillis()) else moved
        checkpoint()
    }

    /** Adds time to the interval; not to a time cap, which is as long as it was set. */
    fun addTime() {
        val current = run?.takeUnless { it.over || it.engine.inCap } ?: return
        run = current.copy(engine = WorkoutEngine.addTime(current.engine))
        checkpoint()
    }

    /**
     * A round of the time cap under way is done: kept at once, since a round is no change of course and a process
     * killed before the next would lose it. Nothing outside a cap's work, or while paused.
     */
    fun roundDone() {
        val current = run ?: return
        val done = current.roundDone()
        if (done === current) return
        run = done
        checkpoint()
    }

    /** Takes back the last round done in the time cap under way, a tap by mistake. */
    fun undoRound() {
        val current = run ?: return
        val undone = current.roundUndone()
        if (undone == current) return
        run = undone
        checkpoint()
    }

    /**
     * Ends the workout now, from the screen or the notification. With a round done it is recorded, ended early,
     * and its summary shows; with none there is nothing worth keeping, and the screen leaves. In the cool-down
     * every round is done: ending there finishes the workout, as its end would.
     */
    override fun end() {
        ticker.catchUp()
        val current = run?.takeUnless { it.over } ?: return
        when {
            current.engine.phase == Phase.CoolDown -> skip()

            current.engine.completedRounds > 0 || current.capRounds.isNotEmpty() -> {
                ticker.stop()
                val stopped = current.copy(running = false, ended = true)
                    .turned(phase = null, clock.nowMillis())
                    .withRecordedHeartRate()
                stopHeartRate()
                run = recorder.finished(stopped, endedEarly = true)
                checkpoint()
                hold(keep = false)
            }

            else -> {
                ticker.stop()
                stopHeartRate()
                run = current.copy(running = false, leaving = true)
                hold(keep = false)
            }
        }
    }

    /** The same workout again from Get ready, from its summary; what the summary said goes to the health store. */
    fun restart() {
        val current = run ?: return
        recorder.rewriteForHealth(current)
        ticker.stop()
        begin(current.id, current.config, current.keepScreenOn, current.body)
    }

    /** How hard the finished workout felt and the summary's note as typed: kept in History with it at once. */
    fun reflect(effort: PerceivedEffort?, note: String) {
        val current = run ?: return
        val reflected = current.copy(effort = effort, note = note.take(PerceivedEffort.NOTE_MAX_LENGTH))
        run = reflected
        if (reflected.entryUid == null) return
        recorder.reflect(reflected)
        checkpoint()
    }

    /** About how many snatches a set the finished workout held, from the summary: kept in History with it at once. */
    fun countSnatches(count: SnatchCount?) {
        val current = run ?: return
        val counted = current.copy(snatches = count)
        run = counted
        if (counted.entryUid == null) return
        recorder.countSnatches(counted)
        checkpoint()
    }

    /** Takes back the BJJ class a finished workout of sparring logged, from the summary's Undo. */
    fun unlogClass() {
        val current = run ?: return
        recorder.unlogClass(current)
        run = current.copy(classLogged = null)
    }

    /**
     * The summary's effort and note in words, for the health store's note: the screen words them, as it words
     * everything. Written to the store as the summary goes ([leave], [restart]), not at every keystroke.
     */
    fun describeForHealth(notes: String?) {
        run = run?.copy(healthNotes = notes)
    }

    /**
     * Reads the finished workout's heart rate from the health store, for its summary, unless it has it; kept in
     * History once found. The screen asks as the summary shows: a watch may not have synced yet, and History's page
     * asks again.
     */
    suspend fun readHeartRate() {
        val finished = run?.takeIf { it.entryUid != null && it.heartRate == null } ?: return
        val heartRate = recorder.heartRate(finished) ?: return
        run = run?.takeIf { it.entryUid == finished.entryUid }?.copy(heartRate = heartRate) ?: return
    }

    // Up to a tick behind the clock: the platform's notifications land within a tenth of a second of the cue.
    override fun upcomingChanges(): List<UpcomingChange> {
        val current = run ?: return emptyList()
        return if (current.running && !current.over) WorkoutEngine.upcomingChanges(current.engine) else emptyList()
    }

    /** The Workout page has gone for good: nothing to keep going, in view or saved. */
    override fun leave() {
        val current = run ?: return
        recorder.rewriteForHealth(current)
        ticker.stop()
        stopHeartRate()
        hold(keep = false)
        run = null
        progressStore.saveWorkoutProgress(null)
    }

    private fun begin(id: Long, config: IntervalConfig, keepScreenOn: Boolean, body: BodySettings) {
        val start = WorkoutEngine.start(config)
        run =
            WorkoutRun(
                id,
                start.state,
                running = true,
                startedAt = clock.nowMillis(),
                keepScreenOn = keepScreenOn,
                body = body,
            )
        hold(keep = true)
        run?.let { startHeartRate(it) }
        play(start.cues, start.state)
        ticker.start(tick)
        checkpoint()
    }

    private fun applyStep(step: Step) {
        val before = run ?: return
        val next = before.stepped(step, clock.nowMillis())
        // A cap left, its time up or skipped, says the rounds done in it before what comes next.
        val leftCap = before.engine.inCap && (!next.engine.inCap || next.engine.block != before.engine.block)
        play(step.cues, next.engine, capOver = if (leftCap) before.roundsInCap else null)
        if (next.engine.isDone) {
            ticker.stop()
            val closed = next.turned(phase = null, clock.nowMillis()).withRecordedHeartRate()
            stopHeartRate()
            val finished = recorder.finished(closed, endedEarly = false)
            hold(keep = false)
            run = finished
        } else {
            run = next
        }
        // A new interval is a change of course; the clock running down within one is not.
        if (next.turnedFrom(before.engine)) checkpoint()
    }

    /**
     * Samples [of]'s heart rate from its own start, taking up the samples it has (a workout restored after its
     * process was killed), so each sample's place says when in the workout it was.
     */
    private fun startHeartRate(of: WorkoutRun) {
        sampler.restore(of.startedAt, of.liveSamples)
        zoneTracker = ZoneTracker(maxBpm = of.maxHeartRate, restingBpm = of.body.restingHeartRate)
        heartRateJob?.cancel()
        liveHeartRate.start(this)
        heartRateJob = heartRateScope.launch { liveHeartRate.readings.collect { onHeartRate(it) } }
    }

    /** Keeps a reading of [bpm] taken while the workout runs, and says a change of zone when the alerts are on. */
    private fun onHeartRate(bpm: Int) {
        val current = run ?: return
        if (!current.running || current.over) return
        val now = clock.nowMillis()
        sampler.add(bpm, now)
        // The trace takes a sample as each begins: every five seconds, not every reading.
        if (sampler.size != current.liveSamples.size) run = current.copy(liveSamples = sampler.samples())
        val cues = settingsStore.cueSettings.value
        if (!cues.heartRateAlerts) return
        val beep = when (zoneTracker.record(bpm, now)) {
            ZoneTransition.EnteredHigh -> Beep.ZoneUp
            ZoneTransition.EnteredRecovery -> Beep.ZoneDown
            null -> return
        }
        if (cues.sound) player.beep(beep)
        if (cues.vibrate) player.vibrate(Haptic.Heartbeat)
    }

    private fun stopHeartRate() {
        heartRateJob?.cancel()
        heartRateJob = null
        liveHeartRate.stop(this)
    }

    private fun WorkoutRun.withRecordedHeartRate(): WorkoutRun {
        val recorded = sampler.summary() ?: return this
        val samples = sampler.samples().takeIf { it.isNotEmpty() }
        return copy(heartRate = recorded, heartRateSamples = samples)
    }

    /**
     * Plays [cues] as the user has them switched on; in a flow, in the words of the move [state] has reached, and in
     * a preset worked a hand at a time with every work but the workout's first a change of hands. [capOver] is the
     * rounds of a time cap these cues end.
     */
    private fun play(cues: List<Cue>, state: WorkoutState, capOver: Int? = null) {
        if (cues.isEmpty()) return
        val step = flowStore.flows.value.matching(state.config)?.stepAt(state)
        val first = state.block == 0 && state.set == 1 && state.round == 1
        val switchHands = !first && presetStore.presets.value.alternateHands(state.config)
        cues.forEach { cue ->
            val ends = capOver.takeIf { cue is Cue.PhaseStarted || cue == Cue.Finished }
            playCue(cue, settingsStore.cueSettings.value, player, step, switchHands, ends, state.config.isSparring)
        }
    }

    /** Keeps the workout going and in view off screen, or lets it go; the platform hears of each once. */
    private fun hold(keep: Boolean) {
        if (keep == kept) return
        kept = keep
        statusKey = null
        val shown = run
        if (keep && shown != null) showStatus(shown) else _status.value = null
        if (keep) background.start() else background.stop()
    }

    /**
     * Shows [shown] off screen, worked out again only when the screen's own state would be ([shownKey]): ticks within
     * one of the clock's seconds show the same, so the course is walked and the outline made a time or two a second,
     * not at each of ten ticks.
     */
    private fun showStatus(shown: WorkoutRun) {
        val key = shown.shownKey
        if (key == statusKey) return
        statusKey = key
        _status.value = shown.status(flowStore.flows.value)
    }

    /** Saves where the workout stands now, for a process killed before the next change to come back to. */
    private fun checkpoint() {
        val current = run ?: return
        progressStore.saveWorkoutProgress(current.toProgress(clock.nowMillis()))
    }
}
