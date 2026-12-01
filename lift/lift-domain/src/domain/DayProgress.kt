package dev.justinsmith.lift.domain

/**
 * The next set of a program day: the [index]-th (from 0) of its [total] laid block after block, the [number]-th
 * (from 1) done in order ([inOrder]), in its [block]-th block (from 0), and, when it opens an EMOM, the
 * [emomMinutes] the EMOM runs for; when it opens a density block, the [densityMinutes] of its cap. In a superset,
 * its [superset] place, [straightOn] when the set after it follows with no rest (its own right side, or the next
 * block's set), [toPartner] when that is the next block's, after the [switchRest] when the superset takes one, and
 * the [round] of the superset's [rounds] it is of.
 */
data class NextSet(
    val set: PlannedSet,
    val index: Int,
    val total: Int,
    val block: Int,
    val emomMinutes: Int?,
    val densityMinutes: Int? = null,
    val number: Int = index + 1,
    val superset: SupersetPlace? = null,
    val straightOn: Boolean = false,
    val toPartner: Boolean = false,
    val round: Int? = null,
    val rounds: Int? = null,
    val switchRest: Int? = null,
)

/**
 * One of the day's blocks as today's plan has it: [done] of its [total] sets done, whether the session [changed]
 * it from the program (its load, its count or its exercise), and for a density block, whose one planned set is
 * its first round, the [rounds] done in its cap (null for any other block).
 */
data class PlanRow(
    val entry: PlanBlock,
    val done: Int,
    val total: Int,
    val changed: Boolean,
    val rounds: Int? = null,
    /** Where it stands in a superset, A1, A2…; null for a block on its own. */
    val superset: SupersetPlace? = null,
) {
    val block: Block get() = entry.block

    /** Whether something is left to change: not every set done, or skipped and so to bring back. */
    val open: Boolean get() = entry.skipped || done < total
}

/** The set to do next once [logged] are done; null once every set of the day is. */
fun ProgramDay.nextSet(logged: List<SetLog>): NextSet? {
    val blocks = blockSets()
    val planned = blocks.flatten()
    val done = plannedDone(planned, logged)
    // The first not done in the order the day is done in: a superset's in turn.
    val order = today.inOrder()
    val at = order.indexOfFirst { !done[it.index] }.takeIf { it >= 0 } ?: return null
    val next = order[at]
    val index = next.index
    val block = next.block
    val starts = blocks.starts()
    // An EMOM's first minute opens it; after a swap, the first minute of the exercise swapped in.
    val entry = today.blocks[block]
    val emomMinutes = if (entry.block.kind == BlockKind.Emom && index == starts[block] + entry.firstOfBlock) {
        blocks[block].size - entry.firstOfBlock
    } else {
        null
    }
    // A density block plans its first round alone, which opens it.
    val densityMinutes = planned[index].capMinutes
    return NextSet(
        planned[index],
        index,
        planned.size,
        block,
        emomMinutes,
        densityMinutes,
        number = at + 1,
        superset = today.supersetPlace(block),
        straightOn = next.straightOn,
        toPartner = next.toPartner,
        round = next.round,
        rounds = next.rounds,
        switchRest = next.switchRest,
    )
}

/** The day's blocks as today's plan has them, with the sets of each [logged] has done. */
fun ProgramDay.planRows(logged: List<SetLog>): List<PlanRow> {
    val sets = blockSets()
    val matched = plannedRounds(sets.flatten(), logged)
    val starts = sets.starts()
    return today.blocks.mapIndexed { i, entry ->
        val size = sets[i].size
        val mine = matched.subList(starts[i], starts[i] + size)
        val rounds = mine.singleOrNull()?.size?.takeIf { entry.block.kind == BlockKind.Density }
        PlanRow(
            entry,
            mine.count { it.isNotEmpty() },
            size,
            changed = entry.block != blocks.getOrNull(i),
            rounds,
            today.supersetPlace(i),
        )
    }
}

/** Where each block's sets start among the day's, laid end to end. */
private fun List<List<PlannedSet>>.starts(): List<Int> = runningFold(0) { at, block -> at + block.size }

/**
 * Of [planned], the first set not yet done by [logged]: the n-th planned set of a lift (and side) is done by
 * the n-th logged one, whatever its bell or reps, so going off plan never blocks what comes next. A set
 * with two bells has no side, so for a one-sided lift a planned double set is done only by a double one; for
 * a lift with no sides, one bell or two does it.
 */
fun nextPlanned(planned: List<PlannedSet>, logged: List<SetLog>): Int? =
    plannedDone(planned, logged).indexOfFirst { !it }.takeIf { it >= 0 }

/**
 * The place in a superset of each set of [logged] that did one of this day's sets in a superset, by id: its block's
 * mark, "A1" or "B2", as [plannedMatches] pairs the planned with the done. A set off the plan has none.
 */
fun ProgramDay.supersetMarks(logged: List<SetLog>): Map<Long, String> {
    val done = plannedMatches(plannedSets(), logged)
    val starts = today.blocks.map { it.plannedSets().size }.runningFold(0) { at, size -> at + size }
    val marks = today.blocks.indices.map { today.supersetPlace(it)?.mark }
    return buildMap {
        marks.forEachIndexed { block, mark ->
            if (mark != null) {
                for (index in starts[block] until starts[block + 1]) done[index]?.let { put(it.id, mark) }
            }
        }
    }
}

/**
 * The sets of [logged] that topped a ladder of this day, by id: each the one that did the last set of a ladder's
 * top rung (its second side, for a lift done a side at a time), as [plannedMatches] pairs the planned with the
 * done. A ladder of the block is each run of its rungs, so three ladders of 1-2-3 top three times. A block cut
 * short tops only the ladders it finished, and one swapped part way tops none: its rungs are two lifts'.
 */
fun ProgramDay.ladderTops(logged: List<SetLog>): Set<Long> {
    val done = plannedMatches(plannedSets(), logged)
    var first = 0
    return buildSet {
        today.blocks.forEach { entry ->
            val sets = entry.plannedSets()
            val block = entry.block
            if (block.kind == BlockKind.Ladder && entry.before == null && block.rounds > 0) {
                val ladder = block.plannedSets().size / block.rounds
                for (index in sets.indices) {
                    if (ladder > 0 && (index + 1) % ladder == 0) done[first + index]?.let { add(it.id) }
                }
            }
            first += sets.size
        }
    }
}
