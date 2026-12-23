package dev.justinsmith.lift.session

import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.lift.data.GearStore
import dev.justinsmith.lift.data.ProgramStore
import dev.justinsmith.lift.data.SetStore
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.LiftSession
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.SessionPlan
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.SupersetRest
import dev.justinsmith.lift.domain.dayOf
import dev.justinsmith.lift.domain.joinedWithNext
import dev.justinsmith.lift.domain.nextSet
import dev.justinsmith.lift.domain.offeredBands
import dev.justinsmith.lift.domain.pairedWithNext
import dev.justinsmith.lift.domain.pickedDayNumber
import dev.justinsmith.lift.domain.planRows
import dev.justinsmith.lift.domain.plannedLoad
import dev.justinsmith.lift.domain.shippedPrograms
import dev.justinsmith.lift.domain.standardBells
import dev.justinsmith.lift.domain.stepped
import dev.justinsmith.lift.domain.withLoad
import dev.justinsmith.lift.domain.withSwitchRest
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Today's plan, on a program day: a block's load, rounds or reps changed, skipped or planned again, another lift
 * swapped in, the next set's load stepped. Each change is worked out in the write, from the session as stored
 * behind every write before it ([SetStore.changeSessionPlan]), so one made straight after another builds on it.
 * And a free session's plan to begin with: a day of a program taken ([pickDay]). The next set's reps stepped
 * ([stepNextCount]) are that set's alone: they change nothing planned, and are kept only until it is logged.
 */
class TodayPlanEditor(
    private val setStore: SetStore,
    private val programStore: ProgramStore,
    private val gearStore: GearStore,
) {
    private val stepped = MutableStateFlow<SteppedCount?>(null)

    /** The next set's count, stepped off the plan's on its card; null as planned. */
    val nextCount: StateFlow<SteppedCount?> = stepped.asStateFlow()

    /**
     * Steps the count of [next], the set up next, one [step] (−1 or +1): a rep, or five seconds of a hold. For that
     * set alone, one that came out short or went over: the plan, and the sets after it, stay as they are.
     */
    fun stepNextCount(step: Int, next: UpNext) {
        if (!next.countSteps) return
        val held = next.set.held
        val by = if (held) SetDraft.SECONDS_STEP else 1
        val most = if (held) SetDraft.MAX_SECONDS else SetDraft.MAX_REPS
        val count = (next.set.reps + step * by).coerceIn(by, most)
        stepped.value = SteppedCount(next.number, next.set.exercise.key, next.planned, count)
    }

    /** The next set's count as planned again: a set was logged, or one taken back. */
    fun clearNextCount() {
        stepped.value = null
    }

    /**
     * Makes the free session in progress day [index] (from 0) of [program]: its sets are up next from here, on
     * today's plan, and the session is logged as the day [pickedDayNumber] says, by where the program followed stands.
     */
    fun pickDay(program: Program, index: Int) {
        setStore.setProgramDay(program.key, program.pickedDayNumber(index, programStore.programDay.value))
    }

    /** Changes block [index] of today's plan by [transform]: its load, rounds or reps. */
    fun changeBlock(index: Int, transform: (Block) -> Block) {
        setStore.changeSessionPlan { session -> today(session)?.let { (plan, _) -> plan.change(index, transform) } }
    }

    /** Skips the rest of block [index] of today's plan: what comes next moves on. */
    fun skipBlock(index: Int) {
        setStore.changeSessionPlan { session ->
            today(session)?.let { (plan, done) -> plan.skip(index, done.getOrElse(index) { 0 }) }
        }
    }

    /**
     * Block [index] of today's plan in a superset resting by [rest], with the one after it when in none; null
     * undoes its superset.
     */
    fun pairBlock(index: Int, rest: SupersetRest?) {
        setStore.changeSessionPlan { session ->
            today(session)?.let { (plan, _) -> plan.pairedWithNext(index, rest) }
        }
    }

    /** Block [index]'s superset in today's plan taking [seconds] between its blocks; null for none. */
    fun switchRest(index: Int, seconds: Int?) {
        setStore.changeSessionPlan { session ->
            today(session)?.let { (plan, _) -> plan.withSwitchRest(index, seconds) }
        }
    }

    /** Joins the block after block [index]'s superset in today's plan to it. */
    fun joinBlock(index: Int) {
        setStore.changeSessionPlan { session -> today(session)?.let { (plan, _) -> plan.joinedWithNext(index) } }
    }

    /** Plans block [index] of today's plan in full again. */
    fun unskipBlock(index: Int) {
        setStore.changeSessionPlan { session -> today(session)?.let { (plan, _) -> plan.unskip(index) } }
    }

    /** Swaps [exercise] in for the sets of block [index] still to do. */
    fun swapBlock(index: Int, exercise: Exercise) {
        setStore.changeSessionPlan { session ->
            today(session)?.let { (plan, done) ->
                val count = done.getOrElse(index) { 0 }
                if (plan.canSwap(index, count)) plan.swap(index, exercise, count) else null
            }
        }
    }

    /**
     * Steps the next set's load one [step] (−1 or +1): a bell, the bar's smallest pair of plates, or a band, as
     * suggested from the sets [before] the session (oldest first), the [draft]'s standing in where the lift has
     * neither a planned load nor a past. The rest of its block takes it, for today.
     */
    fun stepNextLoad(step: Int, before: List<SetLog>, draft: SetDraft, unit: WeightUnit = WeightUnit.Kg) {
        setStore.changeSessionPlan { session ->
            val (plan, _) = today(session) ?: return@changeSessionPlan null
            val next = next(session, before, draft) ?: return@changeSessionPlan null
            val bells = gearStore.bells.value.ifEmpty { standardBells }
            next.load
                .stepped(
                    step,
                    bells,
                    gearStore.bar.value,
                    offeredBands(gearStore.bands.value),
                    unit,
                    gearStore.dumbbells.value,
                )
                ?.let { load -> plan.change(next.block) { it.withLoad(load) } }
        }
    }

    /**
     * What is up next in [session] after the sets [before] it (oldest first), with the gear as it stands now, the
     * [draft] standing in as [upNext] says; null for none.
     */
    fun next(session: LiftSession?, before: List<SetLog>, draft: SetDraft): UpNext? {
        val day = session?.let(::dayOf) ?: return null
        val bands = offeredBands(gearStore.bands.value)
        val bells = gearStore.bells.value
        return upNext(day, session.sets, before, gearStore.bar.value, bands, draft, bells, gearStore.dumbbells.value)
            ?.counted(stepped.value)
    }

    /**
     * Today's plan in [session], as stored rather than as last drawn, and the sets of each block done; null in a
     * free session.
     */
    private fun today(session: LiftSession): Pair<SessionPlan, List<Int>>? {
        val day = dayOf(session) ?: return null
        return day.today to day.planRows(session.sets).map { it.done }
    }

    /** The program day [session] is, with today's plan as it has it; null in a free session. */
    private fun dayOf(session: LiftSession): ProgramDay? =
        programDay(programStore.programDay.value, programStore.programs, session)
}

/** Every program there is: the built-ins, then those the user made. */
internal val ProgramStore.programs: List<Program> get() = shippedPrograms + customPrograms.value

/**
 * The program day [session] is, with today's plan as [session] has it: its own day among [programs] (the day it
 * was started as, or took in a free session), or for one logged before sessions kept their day the program
 * followed's next [day]; null in a free session.
 */
internal fun programDay(day: ProgramDay?, programs: List<Program>, session: LiftSession?): ProgramDay? {
    if (session?.program == null) return null
    return programs.dayOf(session)
        ?: day?.takeIf { it.program.key == session.program }?.copy(plan = session.plan)
}

/**
 * What comes next on [day] after the sets [logged], with its load suggested from every set [before] this session
 * (oldest first) and those logged, the user's [bar] and [bands]: the [draft]'s bell and band stand in for a lift
 * with neither a planned load nor a past, a lift that starts light taking the lightest bell [owned]. Null once the
 * day's sets are done.
 */
internal fun upNext(
    day: ProgramDay,
    logged: List<SetLog>,
    before: List<SetLog>,
    bar: Double?,
    bands: List<Band>,
    draft: SetDraft,
    owned: List<Double>,
    dumbbells: List<Double> = emptyList(),
): UpNext? {
    val next = day.nextSet(logged) ?: return null
    val history = before + logged
    return UpNext(
        set = next.set,
        load = plannedLoad(next.set, history, bar, bands, draft.bellKg, draft.band, owned, dumbbells),
        number = next.number,
        total = next.total,
        emomMinutes = next.emomMinutes,
        block = next.block,
        lastTime = lastTime(before, next.set.exercise, next.set.double),
        densityMinutes = next.densityMinutes,
        superset = next.superset,
        straightOn = next.straightOn,
        toPartner = next.toPartner,
        switchRest = next.switchRest,
        round = next.round,
        rounds = next.rounds,
    )
}

/** The last set of [exercise], with two bells or one ([double]), among [before] (oldest first). */
internal fun lastTime(before: List<SetLog>, exercise: Exercise, double: Boolean): SetLog? =
    before.lastOrNull { it.exercise.key == exercise.key && it.double == double }
