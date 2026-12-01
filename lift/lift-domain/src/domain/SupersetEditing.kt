package dev.justinsmith.lift.domain

// Making, changing and undoing supersets, in a program's day or today's plan: see Supersets.kt for what one is.

/** The superset block [index] of these is marked into, skipped blocks and all; null for none. */
private fun List<Block>.groupOf(index: Int): Superset? = SessionPlan.of(this).marked().firstOrNull { index in it.span }

/**
 * These blocks with the ones at [span] marked a superset of them all, resting by [rest], and after the round taking
 * [switch] seconds between them (the first's, by default); none resting after each.
 */
private fun List<Block>.marked(
    span: IntRange,
    rest: SupersetRest,
    switch: Int? = this[span.first].switchRest,
): List<Block> = mapIndexed { i, block ->
    if (i in span) {
        block.copy(
            superset = rest,
            supersetSize = span.count(),
            switchRest = switch.takeIf { rest == SupersetRest.Shared },
        )
    } else {
        block
    }
}

/**
 * These blocks with block [index]'s superset taking [seconds] between one block and the next, or none for null;
 * unchanged when it is in none or rests after each.
 */
fun List<Block>.withSwitchRest(index: Int, seconds: Int?): List<Block> {
    val group = groupOf(index)?.takeIf { it.rest == SupersetRest.Shared } ?: return this
    return marked(group.span, group.rest, seconds?.takeIf { it > 0 }).keptPaired()
}

/**
 * This day's block [index] in a superset resting by [rest], or with [rest] null out of its superset. A block in a
 * superset changes how its superset rests; one in none is paired with the block after it, that block's own superset
 * undone first, so a block is only ever in one.
 */
fun List<Block>.pairedWithNext(index: Int, rest: SupersetRest?): List<Block> {
    if (index !in indices) return this
    val group = groupOf(index)
    if (rest == null) return unpair(index).keptPaired()
    if (group != null) return marked(group.span, rest).keptPaired()
    if (index + 1 !in indices) return keptPaired()
    return unpair(index + 1).marked(index..index + 1, rest).keptPaired()
}

/**
 * These blocks with the block after block [index]'s superset joined to it, that block's own superset undone first;
 * unchanged when block [index] is in none or its superset holds [MAX_SUPERSET] already.
 */
fun List<Block>.joinedWithNext(index: Int): List<Block> {
    val group = groupOf(index) ?: return this
    val next = group.span.last + 1
    if (group.span.count() >= MAX_SUPERSET || next !in indices) return this
    return unpair(next).marked(group.span.first..next, group.rest).keptPaired()
}

/** These blocks with block [index]'s superset undone, every block of it. */
fun List<Block>.unpair(index: Int): List<Block> {
    val span = groupOf(index)?.span
    return mapIndexed { i, block ->
        if (i == index || span?.contains(i) == true) block.unmarked() else block
    }
}

private fun Block.unmarked(): Block = copy(superset = null, supersetSize = MIN_SUPERSET, switchRest = null)

/** These blocks with every mark that groups nothing taken off: what an editor keeps after any change. */
fun List<Block>.keptPaired(): List<Block> {
    val spans = SessionPlan.of(this).marked().map { it.span }
    return mapIndexed { i, block ->
        if (block.superset != null && spans.none { i in it }) block.unmarked() else block
    }
}

/** Today's plan with block [index] in a superset resting by [rest]: see [List.pairedWithNext]. */
fun SessionPlan.pairedWithNext(index: Int, rest: SupersetRest?): SessionPlan =
    withBlocks(changedBlocks.pairedWithNext(index, rest))

/** Today's plan with block [index]'s superset taking [seconds] between its blocks: see [List.withSwitchRest]. */
fun SessionPlan.withSwitchRest(index: Int, seconds: Int?): SessionPlan =
    withBlocks(changedBlocks.withSwitchRest(index, seconds))

/** Today's plan with the block after block [index]'s superset joined to it: see [List.joinedWithNext]. */
fun SessionPlan.joinedWithNext(index: Int): SessionPlan = withBlocks(changedBlocks.joinedWithNext(index))

private fun SessionPlan.withBlocks(changed: List<Block>): SessionPlan =
    copy(blocks = blocks.mapIndexed { i, entry -> entry.copy(block = changed[i]) })

/**
 * What block [first] can be in a superset with: the [others]' lifts, resting by [rest] (null while they aren't one),
 * with [switchRest] seconds between them, and the lift that could [join] it after its last block (null for none). A
 * block in a superset is offered its superset, [first] its first block.
 */
data class SupersetOffer(
    val first: Int,
    val others: List<Exercise>,
    val rest: SupersetRest?,
    val join: Exercise? = null,
    val switchRest: Int? = null,
) {
    /** How many blocks the superset holds, or would. */
    val size: Int get() = others.size + 1
}

/**
 * What block [index] of today's plan can be a superset with: its superset when it is in one, with the block after
 * it when that could join; else the block after it when the two could pair ([pairable], different lifts, neither
 * skipped); null for neither.
 */
fun SessionPlan.supersetOffer(index: Int): SupersetOffer? {
    val group = supersets().firstOrNull { it.has(index) }
    if (group != null) {
        val others = group.blocks.filter { it != index }.map { blocks[it].block.exercise }
        val joined = joinedWithNext(index)
        val join = (group.span.last + 1).takeIf { joined.supersets().any { g -> it in g.blocks && index in g.blocks } }
        return SupersetOffer(
            group.first,
            others,
            group.rest,
            join?.let { blocks[it].block.exercise },
            group.switchRest,
        )
    }
    val next = blocks.getOrNull(index + 1) ?: return null
    val pairs = pairedWithNext(index, SupersetRest.Shared).supersets().any { it.has(index) && it.has(index + 1) }
    return if (pairs) SupersetOffer(index, listOf(next.block.exercise), null) else null
}

/** What block [index] of these can be a superset with: see [SessionPlan.supersetOffer]. */
fun List<Block>.supersetOffer(index: Int): SupersetOffer? = SessionPlan.of(this).supersetOffer(index)
