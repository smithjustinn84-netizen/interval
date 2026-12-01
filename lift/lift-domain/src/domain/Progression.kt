package dev.justinsmith.lift.domain

import dev.justinsmith.interval.timer.WeightUnit

/**
 * Of [planned], the set [logged] did each, or null for one not done: the n-th planned set of a lift (and side)
 * by the n-th logged one, as [nextPlanned] counts them.
 */
fun plannedMatches(planned: List<PlannedSet>, logged: List<SetLog>): List<SetLog?> =
    plannedRounds(planned, logged).map { it.firstOrNull() }

/**
 * Of [planned], the sets [logged] did each: one at most, as [plannedMatches] has it, except a density block's first
 * round ([PlannedSet.capMinutes]). That is the first set of its lift left on either side, and it takes every later
 * one logged within the cap of it, timed from that round's log: never earlier than the clock's, so a round tapped
 * as the cap ends counts however quick the first was, and a round past it counts toward the block after. Empty
 * for one not done.
 */
fun plannedRounds(planned: List<PlannedSet>, logged: List<SetLog>): List<List<SetLog>> {
    val byKey = logged.working().groupBy { it.exercise.key to it.side }.mapValues { (_, sets) -> ArrayDeque(sets) }
    return planned.map { set ->
        val cap = set.capMinutes
            ?: return@map listOfNotNull(byKey[set.exercise.key to set.side]?.removeFirstOrNull())
        val ofLift = byKey.filterKeys { (key, _) -> key == set.exercise.key }.values
        val first = ofLift.mapNotNull { it.firstOrNull() }.minByOrNull { it.loggedAtEpochMillis }
            ?: return@map emptyList()
        val until = first.loggedAtEpochMillis + cap * EmomClock.MINUTE_MILLIS
        ofLift.flatMap { sets ->
            sets.filter { it.loggedAtEpochMillis in first.loggedAtEpochMillis..until }.also { sets.removeAll(it) }
        }.sortedBy { it.loggedAtEpochMillis }
    }
}

/** What weight added to bodyweight goes up by in kilograms. */
const val ADDED_KG_STEP = 2.5

/** What weight added to bodyweight goes up by in pounds. */
const val ADDED_LB_STEP = 5.0

/** A hold goes up by five seconds, as the Log sheet steps it. */
internal const val HOLD_STEP = 5

/** An EMOM runs no longer than an hour, as the Log sheet allows. */
private const val EMOM_MAX_MINUTES = 60

/** Where a block done in full stands: a [Step] to take next time, or [ToppedOut], nothing left to step to. */
sealed interface Rung {
    data class Step(val to: Block) : Rung

    /** Every step at this load used, and nothing heavier to go to. */
    data object ToppedOut : Rung
}

/**
 * What [block] could ask for next time, [done] being the set logged for each of its planned sets: null unless
 * every one was done, at its reps (or a hold's seconds) or more and at its load or more; see [rungOf].
 */
fun nextStep(
    block: Block,
    done: List<SetLog?>,
    gear: Gear,
    rest: Int = RestClock.DEFAULT_SECONDS,
    unit: WeightUnit = WeightUnit.Kg,
): Block? = (rungOf(block, done, gear, rest, unit) as? Rung.Step)?.to

/**
 * Where [block] stands, [done] being the set logged for each of its planned sets: null unless every one was done at
 * its plan (a ladder's every rung), and for a density block, which steps by its rounds ([densityStep]). The load is
 * the plan's, or with none named the lightest done.
 *
 * Bells come in fixed sizes, so a bell lift climbs at the same bell first, by how big the jump to the next one of
 * [gear]'s bells is ([SMALL_JUMP], [BIG_JUMP]), each rung tried in turn:
 * 1. a block building within a [Block.ranged] range, a rep more until its top;
 * 2. denser, before a medium or big jump: rest [RestClock.STEP_SECONDS] shorter (its own, else [rest]), down to 30
 *    seconds for a thrown lift and 60 for any other; an unranged EMOM a rep more a minute instead, up to 10 or 5
 *    and only while the minute's work fits [EMOM_WORK_SECONDS], never a complex's;
 * 3. more, before a medium or big jump: a set, up to 10 or 5; an unranged EMOM a minute, up to half as many again
 *    as it started at ([EMOM_MINUTES_GROWTH]) and never past 30, a ranged one none; a ladder another, up to 5,
 *    then one that climbs from 1 a rung, up to 5;
 * 4. before a big jump, or with none heavier owned, a harder lift at the same bell ([variationOf]), once;
 * 5. the next bell, back as the block started ([Block.origin]), its own lift again, at the bottom of its range.
 * With no bell heavier and nothing left, it has [Rung.ToppedOut], except sets with no range, which take a rep more
 * up to [BALLISTIC_MAX_SET_REPS] or [GRIND_MAX_SET_REPS]: never a get-up, done a rep at a time. A carry or hold of a
 * bell goes five seconds more up to [CARRY_MAX_SECONDS], then the next bell back at its seconds.
 *
 * Every other load keeps its own steps: a hold five seconds more, up to [CORE_HOLD_MAX_SECONDS]; within a range a
 * rep more, then the next load at its bottom; else the next load: [BAR_KG_STEP] more on the bar, [ADDED_KG_STEP] more
 * added to bodyweight, the next of [gear]'s bands heavier, else a rep more up to [PLAIN_MAX_SET_REPS]; an EMOM a
 * minute more, up to half as many again; a ladder another, then a rung.
 *
 * A block done with two bells steps only to a weight of [Gear.pairs], the bells owned two of, once the user has said
 * which those are; with none said, to any of [Gear.bells]. It moves to two bells at the same bell only once
 * [Gear.pairs] has it. A dumbbell lift climbs the same ladder among [Gear.dumbbells], every size a pair, with no
 * harder lift to turn to.
 */
fun rungOf(
    block: Block,
    done: List<SetLog?>,
    gear: Gear,
    rest: Int = RestClock.DEFAULT_SECONDS,
    unit: WeightUnit = WeightUnit.Kg,
): Rung? {
    if (block.kind == BlockKind.Density) return null
    val sets = doneInFull(block, done) ?: return null
    val at = loadDone(block, sets, gear.bands) ?: return null
    return when {
        block.exercise.measure == Measure.Time && at is Load.Sized ->
            bellHoldRung(block, at, gear.sizesOf(at), gear.pairsOf(at), HOLD_STEP)

        block.exercise.measure == Measure.Time ->
            block.copy(reps = block.reps + HOLD_STEP).takeIf { it.reps <= CORE_HOLD_MAX_SECONDS }?.let(Rung::Step)

        at is Load.Sized -> bellRung(block, at, gear.sizesOf(at), gear.pairsOf(at), rest)

        else -> otherRung(block, at, gear.bands, unit)
    }
}

/** The sizes [at] steps among: the bells, or the dumbbells. */
private fun Gear.sizesOf(at: Load.Sized): List<Double> = when (at) {
    is Load.Bell -> bells
    is Load.Dumbbell -> dumbbells
}

/** Of those, the sizes owned two of once any are said: a bell's pairs; every dumbbell is one of a pair. */
private fun Gear.pairsOf(at: Load.Sized): Set<Double> = when (at) {
    is Load.Bell -> pairs
    is Load.Dumbbell -> emptySet()
}

/** [block], done at [at], a load other than a bell, a rung up, as [rungOf] lays its steps out. */
private fun otherRung(block: Block, at: Load, bands: List<Band>, unit: WeightUnit): Rung? {
    val range = block.ranged
    val next = when {
        range != null && block.reps < range.top -> block.copy(reps = block.reps + 1)

        range != null -> return heavier(block, at, bands, unit)?.copy(reps = range.bottom, rest = null)?.let(Rung::Step)
            ?: Rung.ToppedOut

        block.kind == BlockKind.Emom -> block.copy(rounds = block.rounds + 1, origin = block.origin ?: block)
            .takeIf { block.rounds < block.mostMinutes(EMOM_MAX_MINUTES) }

        block.kind == BlockKind.Ladder -> moreLadder(block)

        block.kind == BlockKind.Sets -> heavier(block, at, bands, unit)?.copy(rest = null)
            ?: block.copy(reps = block.reps + 1).takeIf { block.reps < PLAIN_MAX_SET_REPS }

        else -> null
    }
    return next?.let(Rung::Step)
}

/**
 * The load [block] was done at in [sets], of its lift's equipment: the plan's, or with none named the lightest
 * done. Band work was done at the plan's band if every set used it or a heavier one, else at the lightest used;
 * null when a set of it kept no band.
 */
private fun loadDone(block: Block, sets: List<SetLog>, bands: List<Band>): Load? {
    val kg = block.load?.kg ?: sets.minOf { it.load.kg }
    return when (val at = Load.of(block.exercise.equipment, kg, block.double)) {
        is Load.Banded -> bandUsed(block, sets, bands)?.let(Load::Banded)
        is Load.Bell, is Load.Dumbbell, is Load.Bar, is Load.Bodyweight, Load.Mat -> at
    }
}

/**
 * [block] at the next load up from [at], not a bell: a step more on the bar in [unit] ([BAR_KG_STEP] or
 * [BAR_LB_STEP]), [ADDED_KG_STEP] or [ADDED_LB_STEP] more added to bodyweight, the next of [bands] heavier.
 * Null with none heavier, or none to add.
 */
private fun heavier(block: Block, at: Load, bands: List<Band>, unit: WeightUnit): Block? {
    val next = when (at) {
        is Load.Bar -> stepBarKg(at.kg, 1, bar = null, unit)?.takeIf { it > at.kg }?.let(Load::Bar)

        is Load.Bodyweight -> when {
            at.kg <= 0 -> null
            unit == WeightUnit.Lb -> Load.Bodyweight(lbToKg(bellWeight(at.kg, WeightUnit.Lb) + ADDED_LB_STEP))
            else -> Load.Bodyweight(at.kg + ADDED_KG_STEP)
        }

        is Load.Banded -> at.band?.let { b -> bands.firstOrNull { it.position > b.position && !it.archived } }
            ?.let(Load::Banded)

        is Load.Bell, is Load.Dumbbell, Load.Mat -> null
    }
    return next?.let { block.copy(load = it) }
}

/** The sets [done] for [block], when every one was done and met its plan; else null. */
internal fun doneInFull(block: Block, done: List<SetLog?>): List<SetLog>? =
    done.filterNotNull().takeIf { it.isNotEmpty() && it.size == done.size && metPlan(block, it) }

/**
 * Whether every one of [sets], the n-th done for the n-th of [block]'s planned sets, was at its reps (a hold's
 * seconds, a ladder's rung) or more, and the block's load or more.
 */
private fun metPlan(block: Block, sets: List<SetLog>): Boolean {
    val held = block.exercise.measure == Measure.Time
    val planned = block.plannedSets()
    val short = sets.withIndex().any { (i, set) ->
        (if (held) set.seconds ?: 0 else set.reps) < (planned.getOrNull(i)?.reps ?: block.reps)
    }
    if (short) return false
    val load = block.load ?: return true
    // A band weighs nothing, so none is under it here: whether one was lighter is bandUsed's to say.
    return sets.none { it.load.kg < load.kg }
}

/** The band [block] was done with: the plan's, if every set used it or a heavier one, else the lightest used. */
private fun bandUsed(block: Block, sets: List<SetLog>, bands: List<Band>): Band? {
    val used = sets.map { set -> set.load.band?.let { b -> bands.firstOrNull { it.id == b.id } ?: b } ?: return null }
    val lightest = used.minBy { it.position }
    val planned = block.load?.band?.let { named -> bands.firstOrNull { it.id == named.id } } ?: return lightest
    return planned.takeIf { lightest.position >= planned.position }
}

/**
 * The step up each of [day]'s blocks earned, done as [logged]: one for each block of today's plan done in full
 * at its plan, as [nextStep] has it, from the block as it was done. A block swapped part way earns none. A density
 * block steps by [densityStep], its rounds today after those in the sessions [before] this one.
 */
fun progressions(
    day: ProgramDay,
    logged: List<SetLog>,
    gear: Gear,
    rest: Int = RestClock.DEFAULT_SECONDS,
    before: List<LiftSession> = emptyList(),
    unit: WeightUnit = WeightUnit.Kg,
): List<BlockChange> =
    // A test is done as it stands each time, or two attempts measure different things.
    if (day.program.test) {
        emptyList()
    } else {
        blocksDone(day, logged).mapNotNull { done ->
            val block = done.block
            val next = if (block.kind == BlockKind.Density) {
                densityStep(block, done.done, densityRounds(block, day.program, before) + done.rounds)
            } else {
                nextStep(block, done.done, gear, rest, unit)
            }
            next?.let { BlockChange(done.index, block, it) }
        }
    }

/**
 * Of [day]'s blocks, done as [logged], those with every step at their load used and nothing heavier to go to:
 * [Rung.ToppedOut]. They have earned more than [rungOf] can offer.
 */
fun toppedOut(
    day: ProgramDay,
    logged: List<SetLog>,
    gear: Gear,
    rest: Int = RestClock.DEFAULT_SECONDS,
    unit: WeightUnit = WeightUnit.Kg,
): List<Block> =
    if (day.program.test) {
        emptyList()
    } else {
        blocksDone(day, logged).mapNotNull { (_, block, done) ->
            block.takeIf { rungOf(block, done, gear, rest, unit) == Rung.ToppedOut }
        }
    }

/**
 * Block [index] of a day's plan, the set logged for each of its planned sets (null for one not done), and the
 * [rounds] it came to: the sets logged for it, a density block's every round.
 */
internal data class BlockDone(val index: Int, val block: Block, val done: List<SetLog?>, val rounds: Int)

/** Each block of today's plan neither swapped part way nor skipped, with what was done of it. */
internal fun blocksDone(day: ProgramDay, logged: List<SetLog>): List<BlockDone> {
    val sets = day.blockSets()
    val matches = plannedRounds(sets.flatten(), logged)
    var start = 0
    return day.today.blocks.mapIndexedNotNull { i, entry ->
        val done = matches.subList(start, start + sets[i].size)
        start += sets[i].size
        BlockDone(i, entry.block, done.map { it.firstOrNull() }, done.sumOf { it.size })
            .takeIf { entry.before == null && !entry.skipped }
    }
}
