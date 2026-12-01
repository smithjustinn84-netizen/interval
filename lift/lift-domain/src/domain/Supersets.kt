package dev.justinsmith.lift.domain

// Supersets: two to four blocks side by side done in turn, a set of the first (A1), then a set of the second (A2),
// and so on, round by round. Each stays a block of its own, so everything that reads a block (its progression, an
// easier day, a swap, what was done of it) reads it as before; only the order its sets are done in, and the rest
// between them, change. Two are a superset, three a triset, four a giant set.

/** The fewest blocks a superset holds: a pair. */
const val MIN_SUPERSET = 2

/** The most blocks a superset holds: A1 to A4. */
const val MAX_SUPERSET = 4

/** How a superset rests: once after each round of its blocks, going straight from one to the next, or after each. */
enum class SupersetRest { Shared, Alternating }

/** The short rests a superset resting after the round can take between its blocks, in seconds ([Block.switchRest]). */
val SWITCH_RESTS = listOf(15, 30, 45)

/**
 * A superset: the blocks at [span] marked as one ([Block.supersetSize] of them), done as [blocks], those of them not
 * skipped, resting by [rest]; the [letter]-th of the day's (from 0, A's 0), so its blocks are A1, A2…, then B1, B2….
 * Resting after the round, [switchRest] seconds between one block and the next; null for none.
 */
data class Superset(
    val blocks: List<Int>,
    val rest: SupersetRest,
    val letter: Int,
    val span: IntRange,
    val switchRest: Int? = null,
) {
    val first: Int get() = blocks.first()
    val last: Int get() = blocks.last()

    fun has(block: Int): Boolean = block in blocks
}

/**
 * Where a block stands in its superset: the [letter]-th ([Superset.letter]), at [position] (from 0) of its
 * [members]' lifts, done in turn with the others, resting by [rest].
 */
data class SupersetPlace(
    val letter: Int,
    val position: Int,
    val members: List<Exercise>,
    val rest: SupersetRest,
) {
    /** Its mark, "A1", "A2"…. */
    val mark: String get() = "${'A' + letter}${position + 1}"

    /** How many blocks its superset holds. */
    val size: Int get() = members.size

    /** The other blocks' lifts, in order. */
    val others: List<Exercise> get() = members.filterIndexed { i, _ -> i != position }

    /** The lift done after it in a round; null for the round's last. */
    val next: Exercise? get() = members.getOrNull(position + 1)
}

/** Whether a block can be one of a superset: sets, of a counted lift or a hold, never an EMOM, a ladder or a cap. */
val Block.pairable: Boolean get() = kind == BlockKind.Sets

/**
 * The day's supersets as marked, in order, skipped blocks and all: [Block.supersetSize] blocks side by side group when
 * each is marked to rest the same way and to group as many, each [pairable], no two of the same lift (swapped ones
 * too). A mark with no such group beside it groups nothing: the block runs on its own.
 */
internal fun SessionPlan.marked(): List<Superset> {
    val groups = mutableListOf<Superset>()
    var i = 0
    while (i < blocks.size - 1) {
        val span = groupAt(i)
        if (span != null) {
            val first = blocks[i].block
            val rest = first.superset ?: error("marked")
            val switch = first.switchRest?.takeIf { rest == SupersetRest.Shared && it > 0 }
            groups += Superset(span.toList(), rest, groups.size, span, switch)
            i = span.last + 1
        } else {
            i++
        }
    }
    return groups
}

/** The blocks from [i] that group as marked there; null for none. */
private fun SessionPlan.groupAt(i: Int): IntRange? {
    val rest = blocks[i].block.superset ?: return null
    val size = blocks[i].block.supersetSize
    if (size !in MIN_SUPERSET..MAX_SUPERSET) return null
    val span = i until i + size
    if (span.last > blocks.lastIndex) return null
    val members = span.map { blocks[it] }
    if (members.any { it.block.superset != rest || it.block.supersetSize != size || !it.block.pairable }) return null
    // The n-th set of a lift is done by its n-th logged: a lift in two of them would be done out of turn.
    val lifts = members.flatMap { it.lifts() }
    return span.takeIf { lifts.size == lifts.toSet().size }
}

/**
 * The day's supersets, in order: those marked ([marked]), each of the blocks of it not skipped. One that comes to
 * fewer than two runs as blocks on their own, and the rest are lettered in turn.
 */
fun SessionPlan.supersets(): List<Superset> = marked()
    .map { group -> group.copy(blocks = group.blocks.filter { !blocks[it].skipped }) }
    .filter { it.blocks.size >= MIN_SUPERSET }
    .mapIndexed { letter, group -> group.copy(letter = letter) }

/** The supersets of these blocks, as programmed: see [SessionPlan.supersets]. */
fun List<Block>.supersets(): List<Superset> = SessionPlan.of(this).supersets()

/** Where block [index] stands in a superset; null when it is in none. */
fun SessionPlan.supersetPlace(index: Int): SupersetPlace? = supersets().placeOf(index, this)

/** Where block [index] of these stands in a superset; null when it is in none. */
fun List<Block>.supersetPlace(index: Int): SupersetPlace? = SessionPlan.of(this).supersetPlace(index)

private fun List<Superset>.placeOf(index: Int, plan: SessionPlan): SupersetPlace? {
    val group = firstOrNull { it.has(index) } ?: return null
    return SupersetPlace(
        group.letter,
        group.blocks.indexOf(index),
        group.blocks.map { plan.blocks[it].block.exercise },
        group.rest,
    )
}

private fun PlanBlock.lifts(): Set<String> = setOfNotNull(block.exercise.key, before?.exercise?.key)

/**
 * One of the day's planned sets in the order it is done: the [index]-th of them laid block after block (as
 * [ProgramDay.plannedSets] has them, which is how sets logged are matched), in block [block]. [straightOn] when it
 * goes straight on to the next with no rest: in a superset, a one-sided lift's left side before its right, and a
 * set before the next block's when the superset rests after the round ([toPartner]), resting once after. In a
 * superset, the [round] it is of (from 1) of the [rounds] its longest block comes to; null for a block on its own.
 * Going on to the next block, the [switchRest] between them, when the superset takes one: then it rests that long
 * rather than going straight on.
 */
data class OrderedSet(
    val index: Int,
    val set: PlannedSet,
    val block: Int,
    val straightOn: Boolean,
    val toPartner: Boolean = false,
    val round: Int? = null,
    val rounds: Int? = null,
    val switchRest: Int? = null,
)

/**
 * Today's sets in the order they are done: each block's in turn, but a superset's round by round, a round of its
 * first block (both sides of a one-sided lift), then of its second, and so on, a shorter block's rounds dropping out
 * once done. A skipped block of a superset keeps the sets it did, before the superset's.
 */
fun SessionPlan.inOrder(): List<OrderedSet> {
    val sets = blocks.map { it.plannedSets() }
    val starts = sets.runningFold(0) { at, block -> at + block.size }
    val groups = supersets().associateBy { it.span.first }
    val order = mutableListOf<OrderedSet>()
    fun place(block: Int, at: Int) = OrderedSet(starts[block] + at, sets[block][at], block, straightOn = false)

    // A round of a block in a superset, its left side going straight on to its right: the group rests as a whole.
    fun roundOf(block: Int, sides: List<Int>) = sides.mapIndexed { at, set ->
        place(block, set).copy(straightOn = at < sides.lastIndex)
    }
    var i = 0
    while (i < blocks.size) {
        val group = groups[i]
        if (group == null) {
            sets[i].indices.forEach { order += place(i, it) }
            i++
            continue
        }
        // A block of it skipped keeps the sets it did, which come first.
        group.span.filter { !group.has(it) }.forEach { skipped ->
            sets[skipped].indices.forEach { order += place(skipped, it) }
        }
        val rounds = group.blocks.map { roundsIn(sets[it]) }
        val count = rounds.maxOf { it.size }
        for (round in 0 until count) {
            val members = group.blocks.indices.mapNotNull { m ->
                rounds[m].getOrNull(round)?.takeIf { it.isNotEmpty() }?.let { group.blocks[m] to it }
            }
            members.forEachIndexed { k, (block, sides) ->
                val done = roundOf(block, sides).map { it.copy(round = round + 1, rounds = count) }
                // Resting after the round, its last set of each block but the last goes straight on to the next.
                order += if (group.rest == SupersetRest.Shared && k < members.lastIndex) {
                    done.dropLast(1) + done.takeLast(1).map {
                        it.copy(straightOn = group.switchRest == null, toPartner = true, switchRest = group.switchRest)
                    }
                } else {
                    done
                }
            }
        }
        i = group.span.last + 1
    }
    return order
}

/** These sets of a block in rounds, by place: a round of a one-sided lift is its left then its right. */
private fun roundsIn(sets: List<PlannedSet>): List<List<Int>> {
    val rounds = mutableListOf<MutableList<Int>>()
    sets.forEachIndexed { at, set ->
        if (set.side != Side.Right || rounds.isEmpty()) rounds += mutableListOf(at) else rounds.last() += at
    }
    return rounds
}
