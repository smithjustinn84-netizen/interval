package dev.justinsmith.lift.session

import dev.justinsmith.interval.platform.DEFAULT_MAX_BPM
import dev.justinsmith.interval.platform.HeartRateZone
import dev.justinsmith.interval.platform.LiveHeartRateState
import dev.justinsmith.interval.platform.heartRateZone
import dev.justinsmith.interval.timer.WeekStanding
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.timer.formatElapsed
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.DensityDone
import dev.justinsmith.lift.domain.DensityState
import dev.justinsmith.lift.domain.EmomState
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.HoldState
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.Pace
import dev.justinsmith.lift.domain.PersonalRecord
import dev.justinsmith.lift.domain.PlanChanges
import dev.justinsmith.lift.domain.PlanRow
import dev.justinsmith.lift.domain.PlannedSet
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.domain.RestClock
import dev.justinsmith.lift.domain.RestState
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.domain.SupersetPlace
import dev.justinsmith.lift.domain.TestResult
import dev.justinsmith.lift.domain.bands
import dev.justinsmith.lift.domain.builtInPrograms
import dev.justinsmith.lift.domain.ladderTops
import dev.justinsmith.lift.domain.offeredBands
import dev.justinsmith.lift.domain.offeredExercises
import dev.justinsmith.lift.domain.recordSetIds
import dev.justinsmith.lift.domain.standardBells
import dev.justinsmith.lift.domain.testOf
import dev.justinsmith.lift.library.ExerciseDetailUiState
import dev.justinsmith.lift.library.LibraryList

/**
 * A session just finished, for the summary: it as saved and the records it set; for a program day changed,
 * the [changes] to offer to keep, the names the user's programs already have, and once kept, the program they
 * were [kept] in.
 */
data class Finished(
    val session: LiftSession,
    val records: List<PersonalRecord>,
    /** Where the week stands with this session in it. */
    val week: WeekStanding? = null,
    val changes: PlanChanges? = null,
    val taken: Set<String> = emptySet(),
    val kept: ProgramKey? = null,
    /** The user's bands, to name a band a change plans by. */
    val bands: List<Band> = emptyList(),
    /** The program this session finished, when it was its last day. */
    val lastDayOf: Program? = null,
    /** Its blocks done in full at the top of their range, with no heavier load to go to. */
    val toppedOut: List<Block> = emptyList(),
    /** The summary's note as typed; [session] holds it as kept, trimmed. */
    val note: String = "",
    /** Whether it was a heavy day on the grip: half again a usual day's of the last four weeks. */
    val heavyGrip: Boolean = false,
    /** Whether it had enough snatches or one-hand swings to say how to look after the hands. */
    val handCare: Boolean = false,
    /** The lifts it did faster than ever at the same weight, from sets logged as they were done. */
    val paces: List<Pace> = emptyList(),
    /** Each lift whose reps ever crossed a milestone in it, and the milestone: 1,000 swings. */
    val milestones: List<Pair<Exercise, Int>> = emptyList(),
    /** The most snatches in any five minutes of it, when that beat every session before; else null. */
    val snatchTest: Int? = null,
    /** The most Armor Building Complexes in any twenty minutes of it, when that beat every session before. */
    val armorBuilding: Int? = null,
    /** Its density blocks, each with the rounds it came to and whether that beat the block's best. */
    val densities: List<DensityDone> = emptyList(),
    /** For a test's session, what the attempt came to against the last at its load; null for any other. */
    val test: TestResult? = null,
    /** The max heart rate its zones are worked out from: the one set in Settings, or the default. */
    val maxHeartRate: Int = DEFAULT_MAX_BPM,
)

/**
 * The plan's next set: which of [total] it is, with its [load] as suggested, and whether it opens an EMOM of
 * [emomMinutes].
 */
data class UpNext(
    val set: PlannedSet,
    val load: Load,
    val number: Int,
    val total: Int,
    val emomMinutes: Int?,
    /** Which of the day's blocks it is in, from 0. */
    val block: Int = 0,
    /** The last set of the lift in a session before this one, to go by; null the first time. */
    val lastTime: SetLog? = null,
    /** When it opens a density block, the minutes of its cap. */
    val densityMinutes: Int? = null,
    /** Where its block stands in a superset, A1 or A2; null for a block on its own. */
    val superset: SupersetPlace? = null,
    /** Whether the set after it follows with no rest: its own right side, or the superset's other set. */
    val straightOn: Boolean = false,
    /** Whether the set after it, with no rest, is the superset's other set, the pair sharing one after. */
    val toPartner: Boolean = false,
    /** Going on to the superset's next block, the short rest between them; null going straight on. */
    val switchRest: Int? = null,
    /** In a superset, the round it is of (from 1) of the [rounds] its longest block comes to; null for none. */
    val round: Int? = null,
    val rounds: Int? = null,
    /** The reps, or a hold's seconds, the plan asks for: [set]'s own, unless they were stepped for this set alone. */
    val planned: Int = set.reps,
) {
    /**
     * Whether its count can be stepped on the card: not an EMOM's or a density block's, whose reps are every
     * round's rather than one set's.
     */
    val countSteps: Boolean get() = emomMinutes == null && densityMinutes == null

    /** This set with the count it was [stepped] to, when that was this set; as planned otherwise. */
    fun counted(stepped: SteppedCount?): UpNext =
        if (stepped != null && stepped.isOf(this)) copy(set = set.copy(reps = stepped.count)) else this
}

/**
 * The next set's reps (a hold's seconds) stepped to [count] on its card, for that set alone: the one that is
 * [number]th in the day, of [exercise], where the plan asks for [planned].
 */
data class SteppedCount(val number: Int, val exercise: String, val planned: Int, val count: Int) {
    fun isOf(next: UpNext): Boolean =
        next.countSteps && next.number == number && next.set.exercise.key == exercise && next.planned == planned
}

/**
 * The session's clocks, which move every tick while a timer runs and every second besides. Apart from
 * [SessionUiState], so only what draws them recomposes as they move.
 */
data class SessionClocks(
    /** How long the session has run: "14:32". */
    val elapsed: String = formatClock(0),
    /** Since the last set, for resting: "0:38"; null before the first. */
    val sinceLast: String? = null,
    /** The rest counting down after a set; null when none is. */
    val rest: RestState? = null,
    val emomState: EmomState? = null,
    val holdState: HoldState? = null,
    val densityState: DensityState? = null,
    /** Live heart-rate reading from the paired sensor while the session is active. */
    val liveHeartRate: LiveHeartRateState = LiveHeartRateState.Unavailable,
    /** The max heart rate its zone is worked out from: the one set in Settings, or the default. */
    val maxHeartRate: Int = DEFAULT_MAX_BPM,
    /** The session's heart rate so far, a sample every five seconds, for the card's line; empty before the first. */
    val liveSamples: List<Int> = emptyList(),
    /** The resting heart rate set in Settings, which with the max gives the zones' reserve; null for none. */
    val restingHeartRate: Int? = null,
) {
    /** How the heart stands for the next set, while a rest counts down with a heart rate read; null otherwise. */
    val restHeart: RestHeart?
        get() = if (rest == null) null else restHeart(liveHeartRate, maxHeartRate, restingHeartRate)

    /**
     * Without the timers, which move at every tick: what the session's tiles and heart show, changing a second at
     * a time, so a screen that reads them through a computed state recomposes no more often.
     */
    val untimed: SessionClocks
        get() = copy(rest = null, emomState = null, holdState = null, densityState = null)

    /** The live heart rate and the max its zone is from, as a badge shows them. */
    val heart: Pair<LiveHeartRateState, Int>
        get() = liveHeartRate to maxHeartRate
}

/** The heart rate during a rest, its [zone], and what it says of the next set. */
data class RestHeart(val bpm: Int, val standing: Standing, val zone: HeartRateZone) {
    enum class Standing {
        /** Still in the middle zone: on its way down. */
        ComingDown,

        /** Back in an easy zone: recovered enough to lift again. */
        Ready,

        /** Still in a hard zone: longer would do more for the next set than starting it now. */
        StillHigh,
    }
}

/** What [state] says of a rest for a heart zoned by [maxBpm] and [restingBpm]; null with no heart read. */
internal fun restHeart(state: LiveHeartRateState, maxBpm: Int, restingBpm: Int? = null): RestHeart? {
    val reading = (state as? LiveHeartRateState.Reading)?.takeIf { it.contact } ?: return null
    val zone = heartRateZone(reading.bpm, maxBpm, restingBpm)
    val standing = when {
        zone.isRecovery -> RestHeart.Standing.Ready
        zone.isHigh -> RestHeart.Standing.StillHigh
        else -> RestHeart.Standing.ComingDown
    }
    return RestHeart(reading.bpm, standing, zone)
}

/**
 * The heart as the session's clocks show it: the live [reading], the [maxHeartRate] and [restingHeartRate] set
 * (null for none) and the [samples] so far.
 */
internal class HeartNow(
    val reading: LiveHeartRateState = LiveHeartRateState.Unavailable,
    val maxHeartRate: Int? = null,
    val samples: List<Int> = emptyList(),
    val restingHeartRate: Int? = null,
)

/** The [session]'s clocks [now], its [timing]'s, and the [heart] as it stands. */
internal fun clocksAt(
    session: LiftSession?,
    now: Long,
    timing: TimerState,
    heart: HeartNow = HeartNow(),
) = SessionClocks(
    elapsed = formatElapsed(session?.elapsedSeconds(now) ?: 0),
    sinceLast = session?.sets?.lastOrNull()?.let {
        formatElapsed(((now - it.loggedAtEpochMillis) / MILLIS_PER_SECOND).toInt())
    },
    rest = timing.restState,
    emomState = timing.emomState,
    holdState = timing.holdState,
    densityState = timing.densityState,
    liveHeartRate = heart.reading,
    maxHeartRate = heart.maxHeartRate ?: DEFAULT_MAX_BPM,
    liveSamples = heart.samples,
    restingHeartRate = heart.restingHeartRate,
)

private const val MILLIS_PER_SECOND = 1_000L

data class SessionUiState(
    val session: LiftSession? = null,
    /**
     * Whether the screen asks to show notifications, for the rest's off screen: from the session's first rest on,
     * and staying so, so it asks once rather than at each rest.
     */
    val asksToShowNotifications: Boolean = false,
    /** The bells the sheet offers: the user's own, or every standard size until they have said. */
    val bells: List<Double> = standardBells,
    val ownsBells: Boolean = false,
    /** The dumbbell sizes owned; with none said the pickers offer every size. */
    val dumbbells: List<Double> = emptyList(),
    /** What the user's barbell weighs empty; null until they have said. */
    val bar: Double? = null,
    /** The bands the sheet offers, lightest first. */
    val bands: List<Band> = offeredBands(bands(emptyList())),
    val draft: SetDraft = SetDraft(),
    /** Whether no program day lays the session out: the Next set card composes [draft]. */
    val free: Boolean = false,
    /**
     * In a free session: the last set of [draft]'s lift in a session before this one, to go by; null the
     * first time.
     */
    val draftLastTime: SetLog? = null,
    /** For a program day: what comes next, or null once its sets are done ([dayDone]). */
    val upNext: UpNext? = null,
    val dayDone: Boolean = false,
    /** For a program day: its blocks as today's plan has them. */
    val plan: List<PlanRow> = emptyList(),
    /** On a taxed day, before the first set: the easier day to offer; null with none. */
    val easier: EasierOffer? = null,
    /** The program day the session is, null for a free one: what names it to the health store. */
    val programDay: ProgramDay? = null,
    /** Every program there is, the built-ins then the user's own: what a free session may take a day of. */
    val programs: List<Program> = builtInPrograms,
    /** The day to do next of the program followed, null with none or it over: marked among the days on offer. */
    val followingDay: ProgramDay? = null,
    /** The rest between sets, in seconds: what a day on offer is timed with. */
    val restSeconds: Int = RestClock.DEFAULT_SECONDS,
    val emom: EmomRun? = null,
    /** A density block running. */
    val density: DensityRun? = null,
    /** A hold being timed on the Log sheet. */
    val hold: HoldRun? = null,
    /** The side to time next, for the same length, after the first side of a one-sided hold. */
    val otherSide: Side? = null,
    val finished: Finished? = null,
    /** A set logged, open on the Log sheet to change: the sheet's draft is it until saved or closed. */
    val editing: SetLog? = null,
    /** The sets of this session that beat a record standing as they were logged: see [recordSetIds]. */
    val recordSetIds: Set<Long> = emptySet(),
    /** The last set logged, when it is one of them: the one to announce. */
    val latestRecord: SetLog? = null,
    /** The sets of this session that topped a ladder of the day's plan: see [ladderTops]. */
    val ladderTopIds: Set<Long> = emptySet(),
    /** Each set of this session done in a superset of the day's plan, by id, and its place: see [supersetMarks]. */
    val supersetMarks: Map<Long, String> = emptyMap(),
    /** What the sheet's picker offers, the ones done lately first, and how it is narrowed. */
    val library: LibraryList = LibraryList(offeredExercises(emptyList())),
    /** The exercise whose page is open, and the user's history with it. */
    val detail: ExerciseDetailUiState? = null,
)

/**
 * How many of a program day's sets are done, of how many, while some are still to do: what Finish asks about before
 * it ends the day early. Null in a free session, and once the day's sets are done.
 */
val SessionUiState.setsToGo: Pair<Int, Int>?
    get() = upNext?.let { it.number - 1 to it.total }

/**
 * The set a rest leads to, its lift and load: the plan's next set, none once the day is done, or in a free session
 * the draft.
 */
val SessionUiState.setComing: Pair<Exercise, Load>?
    get() = if (free) draft.exercise to draft.load else upNext?.let { it.set.exercise to it.load }

/**
 * The reps of a round, when the session is a test against the clock whose cap has run with a whole round logged
 * last: a round the cap cut short can then be added ([SessionViewModel.logPartRound]), since such a test counts
 * every rep and the clock logs whole rounds. Null otherwise, and once the part is in.
 */
val SessionUiState.partRoundOf: Int?
    get() {
        val day = programDay?.takeIf { dayDone && density == null } ?: return null
        val test = testOf(day.program.key)?.takeIf { it.capMinutes != null } ?: return null
        val round = day.today.blocks.firstOrNull()?.block?.reps ?: return null
        val last = session?.sets?.lastOrNull { it.exercise.key == test.exercise.key } ?: return null
        return round.takeIf { it > 1 && last.reps == it }
    }
