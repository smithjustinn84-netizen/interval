@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package dev.justinsmith.lift.today

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.justinsmith.interval.platform.DAY_CHECK_MILLIS
import dev.justinsmith.interval.platform.TimestampFormatter
import dev.justinsmith.interval.platform.WallClock
import dev.justinsmith.interval.platform.days
import dev.justinsmith.lift.data.GearStore
import dev.justinsmith.lift.data.IntervalActivity
import dev.justinsmith.lift.data.IntervalWorkout
import dev.justinsmith.lift.data.LiftReadiness
import dev.justinsmith.lift.data.ProgramStore
import dev.justinsmith.lift.data.SessionStore
import dev.justinsmith.lift.data.SetStore
import dev.justinsmith.lift.data.SportDay
import dev.justinsmith.lift.data.efforts
import dev.justinsmith.lift.data.heartLoads
import dev.justinsmith.lift.data.matSeconds
import dev.justinsmith.lift.data.snatchSets
import dev.justinsmith.lift.domain.BALANCE_DAYS
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.Challenge
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Followed
import dev.justinsmith.lift.domain.GripLoad
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.MuscleBalance
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.Readiness
import dev.justinsmith.lift.domain.ReadinessCheck
import dev.justinsmith.lift.domain.ReadinessReason
import dev.justinsmith.lift.domain.RestClock
import dev.justinsmith.lift.domain.barbellLifts
import dev.justinsmith.lift.domain.besideTheMat
import dev.justinsmith.lift.domain.challenges
import dev.justinsmith.lift.domain.dumbbellLifts
import dev.justinsmith.lift.domain.estimatedMinutes
import dev.justinsmith.lift.domain.gripLoad
import dev.justinsmith.lift.domain.kettlebellLifts
import dev.justinsmith.lift.domain.oneBell
import dev.justinsmith.lift.domain.pairOfBells
import dev.justinsmith.lift.domain.program
import dev.justinsmith.lift.domain.readiness
import dev.justinsmith.lift.domain.sets
import dev.justinsmith.lift.domain.setsOldestFirst
import dev.justinsmith.lift.domain.shippedPrograms
import dev.justinsmith.lift.domain.startingBellKg
import dev.justinsmith.lift.domain.startingDumbbellKg
import dev.justinsmith.lift.domain.startingLoadKg
import dev.justinsmith.lift.domain.suggestedBar
import dev.justinsmith.lift.domain.suggestedBell
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn

data class TodayUiState(
    val last: LiftSession? = null,
    /** When [last] finished: "7:42 AM" today, else its date. */
    val lastWhen: String = "",
    val inProgress: Boolean = false,
    /** Whether the session in progress has sets logged: with none, Start day N on Lift drops it without asking. */
    val openHasSets: Boolean = false,
    /** The program followed, if any, and its next day: null once it is over. */
    val following: Program? = null,
    val programDay: ProgramDay? = null,
    /**
     * The weight to suggest for each bell lift, with one bell and with two, and each barbell lift (with one): the
     * last used for it so.
     */
    val bells: Map<Pair<Exercise, Boolean>, Double> = emptyMap(),
    /** Sets per muscle group over the last [BALANCE_DAYS] days; null until two sessions finished in them. */
    val balance: MuscleBalance? = null,
    /** The rest between sets, which [dayMinutes] is estimated with. */
    val restSeconds: Int = RestClock.DEFAULT_SECONDS,
    /** Programs for someone who grapples or climbs, other than the one followed: two at most; none for anyone else. */
    val suggested: List<Program> = suggestedPrograms(null),
    /** The bells owned, in kg, lightest first. */
    val ownedBells: List<Double> = emptyList(),
    /** The grip's load lately, BJJ's logged days in it; null with nothing in the last four weeks. */
    val grip: GripLoad? = null,
    /** Why today is a day to take easier, as Lift reads it (and Today says); null on any other. */
    val taxed: ReadinessReason? = null,
    /** Whether the program's next day has an easier plan to start it with, on a taxed day. */
    val easier: Boolean = false,
    /** How ready for today's training, from the last session, the mat and the grip. */
    val readiness: ReadinessCheck = ReadinessCheck(Readiness.Normal),
    /** The benchmarks under way: 10,000 swings, the snatch test, and the ABC's best. */
    val challenges: List<Challenge> = emptyList(),
) {
    /** How far through the program followed: the days done of all of them, 1 once it is over. */
    val progress: Float
        get() {
            val program = following ?: return 0f
            val done = programDay?.let { it.number - 1 } ?: program.totalDays
            return done.toFloat() / program.totalDays
        }

    /** About how long [programDay] takes, in minutes; null with none to do. */
    val dayMinutes: Int? get() = programDay?.estimatedMinutes(restSeconds)

    /** The load to show beside [block]: the plan's, else the one last used for its lift, else where it starts. */
    fun suggestedKg(block: Block): Double =
        block.load?.kg ?: bells[block.exercise to block.double] ?: startingLoadKg(block.exercise)
}

/**
 * The program's day, the last session, the balance, and whether a session is in progress. Each state is built on
 * [computation], off the main thread: the suggested load for every lift scans the whole history, and the state
 * is built again on each set logged (the session under way changes with it). Only the first is built on the caller.
 */
class TodayViewModel(
    private val sessionStore: SessionStore,
    private val programStore: ProgramStore,
    private val gearStore: GearStore,
    setStore: SetStore,
    private val intervals: IntervalActivity,
    private val readiness: LiftReadiness,
    private val timestamps: TimestampFormatter,
    private val clock: WallClock,
    dayCheckMillis: Long = DAY_CHECK_MILLIS,
    computation: CoroutineDispatcher = Dispatchers.Default,
) : ViewModel() {
    // Read again each midnight, so the last session's "today" and the balance's weeks move on with the screen open.
    val state: StateFlow<TodayUiState> =
        combine(
            sessionStore.sessions,
            sessionStore.active,
            combine(gearStore.bar, gearStore.bells, gearStore.dumbbells, ::Triple),
            combine(intervals.sportDays, intervals.workouts, ::Pair),
            clock.days(timestamps, dayCheckMillis),
        ) { sessions, active, gear, (sportDays, workouts), _ -> build(sessions, active, gear, sportDays, workouts) }
            .combine(
                combine(
                    programStore.following,
                    programStore.programDay,
                    setStore.restSeconds,
                    gearStore.bells,
                    gearStore.pairs,
                ) { following, day, rest, bells, pairs ->
                    { state: TodayUiState -> state.withProgram(following, day, rest, bells, pairs.isNotEmpty()) }
                },
            ) { state, with -> with(state) }
            .combine(
                combine(sessionStore.sessions, programStore.followed, intervals.workouts) {
                        sessions,
                        followed,
                        workouts,
                    ->
                    { state: TodayUiState -> state.withChallenges(sessions, followed, workouts) }
                },
            ) { state, with -> with(state) }
            // The programs beside the mat and the wall only for someone who trains there.
            .combine(intervals.matOrWall) { state, matOrWall ->
                if (matOrWall) state else state.copy(suggested = emptyList())
            }
            // Lift's reading of the day, as Today has it, taken again as the day turns: it goes by the clock.
            .combine(
                clock.days(timestamps, dayCheckMillis).flatMapLatest {
                    combine(readiness.taxedBy, readiness.easierAhead, ::Pair)
                },
            ) { state, (taxed, easier) -> state.copy(taxed = taxed, easier = easier && taxed != null) }
            .flowOn(computation)
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                build(
                    sessionStore.sessions.value,
                    sessionStore.active.value,
                    Triple(gearStore.bar.value, gearStore.bells.value, gearStore.dumbbells.value),
                    intervals.sportDays.value,
                    intervals.workouts.value,
                ).withProgram(
                    programStore.following.value,
                    programStore.programDay.value,
                    setStore.restSeconds.value,
                    gearStore.bells.value,
                    gearStore.pairs.value.isNotEmpty(),
                ).withChallenges(
                    sessionStore.sessions.value,
                    programStore.followed.value,
                    intervals.workouts.value,
                ).let { if (intervals.matOrWall.value) it else it.copy(suggested = emptyList()) },
            )

    /**
     * [state] with the challenges under way over [sessions] and the interval [workouts]' snatches, the program
     * and the program [followed].
     */
    private fun TodayUiState.withChallenges(
        sessions: List<LiftSession>,
        followed: Followed?,
        workouts: List<IntervalWorkout>,
    ) = copy(
        challenges = challenges(
            sessions,
            clock.nowMillis(),
            followed?.program?.key,
            followed?.startedAtEpochMillis,
            shippedPrograms + programStore.customPrograms.value,
            intervals = workouts.snatchSets,
        ),
    )

    /**
     * Starts the session about to open: [program]'s next day, or a free one with null; none with one in progress.
     * [easier] eases its plan as Lift offers on a taxed day, on the same writer, as Today does.
     */
    fun start(program: ProgramKey?, easier: Boolean = false) {
        sessionStore.startSession(program)
        if (easier) readiness.useEasier()
    }

    /** Drops the session in progress and starts [program]'s next day in its place. */
    fun startOver(program: ProgramKey) {
        sessionStore.discardSession()
        sessionStore.startSession(program)
    }

    private fun build(
        sessions: List<LiftSession>,
        active: LiftSession?,
        gear: Triple<Double?, List<Double>, List<Double>>,
        sportDays: List<SportDay>,
        workouts: List<IntervalWorkout>,
    ): TodayUiState {
        val (bar, owned, dumbbells) = gear
        val now = clock.nowMillis()
        val today = timestamps.dayNumber(now)
        val balanceFrom = today - BALANCE_DAYS + 1
        val last = sessions.firstOrNull()
        val grappling = sportDays.filter { it.grappling }.map { it.epochDay }
        // 15:15's snatches load the grip as Lift's own sets do.
        val lifted = sessions.flatMap { it.sets } + workouts.snatchSets.sets
        val grip = gripLoad(lifted, grappling, today, timestamps::dayNumber, sportDays.matSeconds)
        // What a sensor read of each day, the interval side's and Lift's own.
        val heart = heartLoads(workouts, sportDays, timestamps::dayNumber) + sessions.heartLoads(
            intervals.maxHeartRate.value,
            intervals.restingHeartRate.value,
            timestamps::dayNumber,
        )
        return TodayUiState(
            grip = grip.takeIf { it.chronic > 0 },
            readiness = readiness(sessions, grappling, workouts.efforts, grip, now, timestamps::dayNumber, heart),
            last = last,
            lastWhen = last?.finishedAtEpochMillis?.let { at ->
                if (timestamps.dayNumber(at) == today) timestamps.time(at) else timestamps.date(at)
            }.orEmpty(),
            inProgress = active != null,
            openHasSets = !active?.sets.isNullOrEmpty(),
            // The session in progress is not among [sessions]: its sets count once it finishes.
            balance = MuscleBalance.of(
                sessions.filter { session ->
                    session.finishedAtEpochMillis?.let(timestamps::dayNumber)?.let { it in balanceFrom..today } == true
                },
            ),
            bells = sessions.setsOldestFirst().let { history ->
                kettlebellLifts.flatMap {
                    listOf(it to false, it to true)
                }.associateWith { (exercise, double) ->
                    suggestedBell(exercise, double, history, startingBellKg(exercise, owned))
                } + barbellLifts.associate { (it to false) to suggestedBar(it, history, bar) } +
                    dumbbellLifts.flatMap { listOf(it to false, it to true) }.associateWith { (exercise, double) ->
                        suggestedBell(exercise, double, history, startingDumbbellKg(exercise, dumbbells))
                    }
            },
        )
    }
}

/**
 * [this] with the program followed, its next [day], the [rest] between sets and the [bells] owned, a [pair] among
 * them or not.
 */
private fun TodayUiState.withProgram(
    following: Program?,
    day: ProgramDay?,
    rest: Int,
    bells: List<Double>,
    pair: Boolean,
) = copy(
    following = following,
    programDay = day,
    restSeconds = rest,
    suggested = suggestedPrograms(following, pair),
    ownedBells = bells.sorted(),
)

/**
 * The built-ins for grapplers, which suit a climber's week too, other than [following]: the first two of
 * [besideTheMat] that one bell is enough for, or with a [pair] owned that two are.
 */
fun suggestedPrograms(following: Program?, pair: Boolean = false): List<Program> = besideTheMat.map(::program)
    .filter { (if (pair) it.pairOfBells else it.oneBell) && it.key != following?.key }
    .take(SUGGESTED_SHOWN)

private const val SUGGESTED_SHOWN = 2
