package dev.justinsmith.lift.domain

/** A program the user is making or changing: what the editor holds until it is saved. */
data class ProgramDraft(
    val name: String = "",
    val days: List<List<Block>> = listOf(emptyList()),
    val daysPerWeek: Int = DEFAULT_DAYS_PER_WEEK,
    val weeks: Int = DEFAULT_WEEKS,
) {
    /** A name, and a block on every day: what a [Program] needs. */
    val canSave: Boolean get() = name.isNotBlank() && days.isNotEmpty() && days.none { it.isEmpty() }

    /** With an empty day at the end, up to [MAX_DAYS]. */
    fun addDay(): ProgramDraft = if (days.size < MAX_DAYS) copy(days = days + listOf(emptyList())) else this

    /** Without day [day]; the last day stays. */
    fun removeDay(day: Int): ProgramDraft =
        if (days.size > 1) copy(days = days.filterIndexed { i, _ -> i != day }) else this

    /** With [block] at the end of day [day]. */
    fun addBlock(day: Int, block: Block = NEW_BLOCK): ProgramDraft = mapDay(day) { it + block }

    /**
     * With block [index] of day [day] changed by [transform]: its superset undone once it can no longer be one
     * (another kind than sets, or another block's lift in it).
     */
    fun changeBlock(day: Int, index: Int, transform: (Block) -> Block): ProgramDraft =
        mapDay(day) { blocks -> blocks.mapIndexed { i, b -> if (i == index) transform(b) else b } }

    /** Without block [index] of day [day], its superset undone. */
    fun removeBlock(day: Int, index: Int): ProgramDraft =
        mapDay(day) { blocks -> blocks.unpair(index).filterIndexed { i, _ -> i != index } }

    /**
     * With block [index] of day [day] moved [by] places, earlier for less than 0, out of its superset and splitting
     * any it lands in; past either end, unchanged.
     */
    fun moveBlock(day: Int, index: Int, by: Int): ProgramDraft = mapDay(day) { blocks ->
        val to = index + by
        if (index !in blocks.indices || to !in blocks.indices) {
            blocks
        } else {
            blocks.unpair(index).toMutableList().apply { add(to, removeAt(index)) }
        }
    }

    /**
     * With block [index] of day [day] in a superset resting by [rest], with the block after it when in none; null
     * undoes its superset.
     */
    fun pairWithNext(day: Int, index: Int, rest: SupersetRest?): ProgramDraft =
        mapDay(day) { it.pairedWithNext(index, rest) }

    /** With block [index]'s superset on day [day] taking [seconds] between its blocks; null for none. */
    fun switchRest(
        day: Int,
        index: Int,
        seconds: Int?,
    ): ProgramDraft = mapDay(day) { it.withSwitchRest(index, seconds) }

    /** With the block after block [index]'s superset on day [day] joined to it, up to [MAX_SUPERSET]. */
    fun joinWithNext(day: Int, index: Int): ProgramDraft = mapDay(day) { it.joinedWithNext(index) }

    /** Every change keeps only the marks that pair ([keptPaired]), so a mark left alone never pairs again later. */
    private fun mapDay(day: Int, transform: (List<Block>) -> List<Block>) =
        copy(days = days.mapIndexed { i, blocks -> if (i == day) transform(blocks).keptPaired() else blocks })

    companion object {
        const val DEFAULT_DAYS_PER_WEEK = 3
        const val DEFAULT_WEEKS = 4
        const val MAX_DAYS_PER_WEEK = 7
        const val MAX_WEEKS = 52
        const val MAX_DAYS = 7
        const val MAX_NAME_LENGTH = 40
        const val MAX_ROUNDS = 60
        const val MAX_RUNGS = 10

        /** A block as one is added: 5 sets of 10 two-hand swings. */
        val NEW_BLOCK = Block(BuiltInExercise.TwoHandSwing, rounds = 5, reps = 10)

        /** The rungs a block gets on becoming a ladder. */
        val NEW_RUNGS = listOf(1, 2, 3)

        /** Reps a set gets when a ladder becomes sets or an EMOM. */
        const val NEW_REPS = 5

        /** How far a range climbs when one is turned on, from the reps a block had. */
        const val RANGE_SPAN = 5

        /** Seconds a hold gets when a block becomes one. */
        const val NEW_SECONDS = 30

        /** [program]'s draft, to change it. */
        fun of(program: Program): ProgramDraft =
            ProgramDraft(program.name.orEmpty(), program.days, program.daysPerWeek, program.weeks)
    }
}

/**
 * This block run as [kind]: a ladder gets rungs and sets or an EMOM reps if it had none. A density block caps its
 * minutes within [DensityClock.MIN_MINUTES] to [DensityClock.MAX_MINUTES] and builds within no range; a hold can't
 * be one, and stays as it is. Another kind starts afresh, with no [Block.origin] to go back to.
 */
fun Block.asKind(kind: BlockKind): Block {
    if (kind == BlockKind.Density && exercise.measure == Measure.Time) return this
    if (kind == this.kind) return this
    return copy(
        origin = null,
        kind = kind,
        rounds = if (kind == BlockKind.Density) {
            rounds.coerceIn(DensityClock.MIN_MINUTES, DensityClock.MAX_MINUTES)
        } else {
            rounds
        },
        rungs = if (kind == BlockKind.Ladder && rungs.isEmpty()) ProgramDraft.NEW_RUNGS else rungs,
        reps = if (kind != BlockKind.Ladder && reps < 1) ProgramDraft.NEW_REPS else reps,
        range = range.takeIf { kind != BlockKind.Ladder && kind != BlockKind.Density },
    )
}

/**
 * This block of [exercise]: still with two bells if it was and [exercise] can be, and with them if it must. Its
 * load stays while the equipment does; a hold is only ever sets, and a change between reps and time starts the
 * count afresh. Another lift starts afresh, with no [Block.origin] to go back to.
 */
fun Block.withExercise(exercise: Exercise): Block {
    if (exercise == this.exercise) return this
    val sameMeasure = exercise.measure == this.exercise.measure
    val held = exercise.measure == Measure.Time
    return copy(
        exercise = exercise,
        double = exercise.doubled(double),
        kind = if (held) BlockKind.Sets else kind,
        reps = when {
            sameMeasure -> reps
            held -> ProgramDraft.NEW_SECONDS
            else -> ProgramDraft.NEW_REPS
        },
        load = null,
        range = range.takeIf { !held },
        origin = null,
    ).withLoad(load)
}

/** This block building within a range from its reps, up to [maxReps]; or, [on] false, at fixed reps again. */
fun Block.withRange(on: Boolean, maxReps: Int): Block {
    if (!on) return copy(range = null)
    val bottom = reps.coerceIn(1, maxReps - 1)
    return withRange(RepRange(bottom, (bottom + ProgramDraft.RANGE_SPAN).coerceAtMost(maxReps)))
}

/** This block building within [range], its reps kept within it. */
fun Block.withRange(range: RepRange): Block = copy(range = range, reps = reps.coerceIn(range.bottom, range.top))
