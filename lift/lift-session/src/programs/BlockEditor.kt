package dev.justinsmith.lift.programs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.QuietTextButton
import dev.justinsmith.interval.ui.RepeatButton
import dev.justinsmith.interval.ui.SecondaryButton
import dev.justinsmith.interval.ui.SegmentedPicker
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.ToggleRow
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.BlockKind
import dev.justinsmith.lift.domain.CustomExercise
import dev.justinsmith.lift.domain.DensityClock
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.ExerciseFilters
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.MIN_SUPERSET
import dev.justinsmith.lift.domain.Measure
import dev.justinsmith.lift.domain.ProgramDraft
import dev.justinsmith.lift.domain.RepRange
import dev.justinsmith.lift.domain.SWITCH_RESTS
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.SupersetOffer
import dev.justinsmith.lift.domain.SupersetRest
import dev.justinsmith.lift.domain.asKind
import dev.justinsmith.lift.domain.band
import dev.justinsmith.lift.domain.bandOf
import dev.justinsmith.lift.domain.offeredBands
import dev.justinsmith.lift.domain.offeredExercises
import dev.justinsmith.lift.domain.ownedEquipment
import dev.justinsmith.lift.domain.recentExercises
import dev.justinsmith.lift.domain.standardBells
import dev.justinsmith.lift.domain.weighedKg
import dev.justinsmith.lift.domain.withDouble
import dev.justinsmith.lift.domain.withLoad
import dev.justinsmith.lift.domain.withRange
import dev.justinsmith.lift.library.LibraryList
import dev.justinsmith.lift.session.ExerciseCard
import dev.justinsmith.lift.session.SetDraft
import dev.justinsmith.lift.session.resources.Res
import dev.justinsmith.lift.session.resources.block_add_rung
import dev.justinsmith.lift.session.resources.block_kind
import dev.justinsmith.lift.session.resources.block_kind_density
import dev.justinsmith.lift.session.resources.block_kind_emom
import dev.justinsmith.lift.session.resources.block_kind_ladder
import dev.justinsmith.lift.session.resources.block_kind_sets
import dev.justinsmith.lift.session.resources.block_range
import dev.justinsmith.lift.session.resources.block_range_bottom
import dev.justinsmith.lift.session.resources.block_range_hint
import dev.justinsmith.lift.session.resources.block_range_top
import dev.justinsmith.lift.session.resources.block_remove_rung
import dev.justinsmith.lift.session.resources.block_reps
import dev.justinsmith.lift.session.resources.block_reps_now
import dev.justinsmith.lift.session.resources.block_rounds_density
import dev.justinsmith.lift.session.resources.block_rounds_emom
import dev.justinsmith.lift.session.resources.block_rounds_ladder
import dev.justinsmith.lift.session.resources.block_rounds_sets
import dev.justinsmith.lift.session.resources.block_rung
import dev.justinsmith.lift.session.resources.block_rungs
import dev.justinsmith.lift.session.resources.editor_fewer_cd
import dev.justinsmith.lift.session.resources.editor_more_cd
import dev.justinsmith.lift.session.resources.load_last_time_hint
import dev.justinsmith.lift.session.resources.log_held
import dev.justinsmith.lift.session.resources.superset_alternating
import dev.justinsmith.lift.session.resources.superset_hint
import dev.justinsmith.lift.session.resources.superset_join
import dev.justinsmith.lift.session.resources.superset_off
import dev.justinsmith.lift.session.resources.superset_shared
import dev.justinsmith.lift.session.resources.superset_shared_round
import dev.justinsmith.lift.session.resources.superset_switch_none
import dev.justinsmith.lift.session.resources.superset_switch_title
import dev.justinsmith.lift.session.supersetTitle
import dev.justinsmith.lift.ui.LoadPicker
import dev.justinsmith.lift.ui.exerciseName
import org.jetbrains.compose.resources.stringResource

/** What a block can be made of: the bells and bands to plan with, and the exercises to pick from. */
data class BlockChoices(
    val bells: List<Double>,
    val bands: List<Band>,
    val library: LibraryList,
    /** What the user's barbell weighs empty; null until they have said. */
    val bar: Double? = null,
    /** The dumbbell sizes owned; every size offered until some are. */
    val dumbbells: List<Double> = emptyList(),
)

/**
 * What blocks can be made of: the bells owned (every standard size until some are), the bands not archived,
 * the user's [bar], and the exercises offered, the ones in [history] lately first, narrowed by [filters] but
 * never to archived.
 */
internal fun blockChoices(
    owned: List<Double>,
    bands: List<Band>,
    made: List<CustomExercise>,
    filters: ExerciseFilters,
    history: List<SetLog>,
    bar: Double? = null,
    dumbbells: List<Double> = emptyList(),
): BlockChoices {
    val offered = offeredExercises(made)
    return BlockChoices(
        owned.ifEmpty { standardBells },
        offeredBands(bands),
        LibraryList(
            offered,
            recentExercises(history, offered),
            filters.copy(showArchived = false),
            ownedEquipment(owned, bands, bar, dumbbells),
        ),
        bar,
        dumbbells,
    )
}

/**
 * What a block is: its exercise (Change asks for another through [onPickExercise], when there is one) and the
 * load it names or leaves to last time. [BlockCounts] follows it, under it or beside it.
 */
@Composable
internal fun BlockLoad(
    block: Block,
    choices: BlockChoices,
    onChange: ((Block) -> Block) -> Unit,
    onPickExercise: (() -> Unit)?,
) {
    ExerciseCard(block.exercise, onChange = onPickExercise)
    if (block.exercise.equipment != Equipment.Mat) {
        LoadPicker(
            block.exercise,
            block.double,
            kg = block.load?.weighedKg,
            band = block.load?.band?.let { bandOf(it.id, choices.bands) },
            bells = choices.bells,
            bands = choices.bands,
            onKg = { kg -> onChange { it.copy(load = Load.named(it.exercise.equipment, kg, it.double)) } },
            onBand = { band -> onChange { it.withLoad(band?.let(Load::Banded)) } },
            onDouble = { onChange { it.withDouble(!it.double) } },
            lastTime = true,
            bar = choices.bar,
            dumbbells = choices.dumbbells,
        )
        Text(
            stringResource(Res.string.load_last_time_hint),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
        )
    }
}

/**
 * How much of a block: how it runs (a hold only ever as sets, and fixed with [lockKind]), its rounds from
 * [fewestRounds], and its reps, a hold's length, or a ladder's rungs. The range reps build within is the
 * program's to set, with [rangeEditable]; a session changes only the reps.
 */
@Composable
internal fun BlockCounts(
    block: Block,
    onChange: ((Block) -> Block) -> Unit,
    fewestRounds: Int = 1,
    lockKind: Boolean = false,
    rangeEditable: Boolean = true,
) {
    val held = block.exercise.measure == Measure.Time
    if (!held && !lockKind) {
        GroupLabel(stringResource(Res.string.block_kind))
        val kinds = if (block.kind in offeredKinds) offeredKinds else offeredKinds + block.kind
        // Four kinds on a phone: no check, so the chosen one keeps its whole name.
        SegmentedPicker(kinds, block.kind, { kindName(it) }, { k -> onChange { it.asKind(k) } }, check = false)
    }
    StepperRow(
        roundsName(block.kind),
        block.rounds,
        fewestRounds.coerceAtLeast(leastRounds(block.kind))..maxRounds(block.kind),
        onSet = { n -> onChange { it.copy(rounds = n) } },
    )
    when {
        held -> StepperRow(
            stringResource(Res.string.log_held),
            block.reps,
            SetDraft.SECONDS_STEP..SetDraft.MAX_SECONDS,
            onSet = { n -> onChange { it.copy(reps = n) } },
            step = SetDraft.SECONDS_STEP,
            shown = ::formatClock,
        )

        block.kind == BlockKind.Ladder ->
            RungsEditor(block.rungs, onSet = { rungs -> onChange { it.copy(rungs = rungs) } })

        // A density block's reps are a round's, and step by its rounds beating the best, never within a range.
        rangeEditable && block.kind != BlockKind.Density -> RepsEditor(block, onChange)

        else -> StepperRow(
            stringResource(Res.string.block_reps),
            block.reps,
            1..SetDraft.MAX_REPS,
            onSet = { n -> onChange { it.copy(reps = n) } },
        )
    }
}

/**
 * A counted block's reps: fixed, or built within a range, its bottom and top each a stepper and the reps where
 * it stands kept between them.
 */
@Composable
private fun RepsEditor(block: Block, onChange: ((Block) -> Block) -> Unit) {
    val range = block.ranged
    StepperRow(
        stringResource(if (range != null) Res.string.block_reps_now else Res.string.block_reps),
        block.reps,
        range?.let { it.bottom..it.top } ?: 1..SetDraft.MAX_REPS,
        onSet = { n -> onChange { it.copy(reps = n) } },
    )
    // Work on the mat has no load to go up to, so nothing to build reps towards.
    if (block.exercise.equipment != Equipment.Mat) {
        ToggleRow(
            stringResource(Res.string.block_range),
            stringResource(Res.string.block_range_hint),
            checked = range != null,
            onToggle = { onChange { it.withRange(on = it.ranged == null, maxReps = SetDraft.MAX_REPS) } },
        )
    }
    if (range != null) {
        StepperRow(
            stringResource(Res.string.block_range_bottom),
            range.bottom,
            1 until range.top,
            onSet = { n -> onChange { it.withRange(RepRange(n, range.top)) } },
        )
        StepperRow(
            stringResource(Res.string.block_range_top),
            range.top,
            range.bottom + 1..SetDraft.MAX_REPS,
            onSet = { n -> onChange { it.withRange(RepRange(range.bottom, n)) } },
        )
    }
}

/** A ladder's rungs, a stepper each, with a rung to add at the end or take off it. */
@Composable
private fun RungsEditor(rungs: List<Int>, onSet: (List<Int>) -> Unit) {
    GroupLabel(stringResource(Res.string.block_rungs))
    rungs.forEachIndexed { i, rung ->
        StepperRow(
            stringResource(Res.string.block_rung, i + 1),
            rung,
            1..SetDraft.MAX_REPS,
            onSet = { n -> onSet(rungs.mapIndexed { j, r -> if (j == i) n else r }) },
        )
    }
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        if (rungs.size < ProgramDraft.MAX_RUNGS) {
            SecondaryButton(
                stringResource(Res.string.block_add_rung),
                { onSet(rungs + (rungs.last() + 1)) },
                Modifier.weight(1f),
            )
        }
        if (rungs.size > 1) {
            SecondaryButton(
                stringResource(Res.string.block_remove_rung),
                { onSet(rungs.dropLast(1)) },
                Modifier.weight(1f),
            )
        }
    }
}

/** A number to step by [step] within [range]: its [label], the value as [shown], and − and +. */
@Composable
internal fun StepperRow(
    label: String,
    value: Int,
    range: IntRange,
    onSet: (Int) -> Unit,
    modifier: Modifier = Modifier,
    step: Int = 1,
    shown: (Int) -> String = Int::toString,
) {
    val palette = IntervalTheme.palette
    Row(
        modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.space8),
    ) {
        Text(label, style = IntervalTheme.type.label, color = palette.text, modifier = Modifier.weight(1f))
        Text(shown(value), style = IntervalTheme.type.value, color = palette.text)
        RepeatButton(
            "−",
            stringResource(Res.string.editor_fewer_cd, label),
            enabled = value > range.first,
            onStep = { onSet((value - step).coerceIn(range)) },
        )
        RepeatButton(
            "+",
            stringResource(Res.string.editor_more_cd, label),
            enabled = value < range.last,
            onStep = { onSet((value + step).coerceIn(range)) },
        )
    }
}

@Composable
private fun kindName(kind: BlockKind): String = stringResource(
    when (kind) {
        BlockKind.Sets -> Res.string.block_kind_sets
        BlockKind.Emom -> Res.string.block_kind_emom
        BlockKind.Ladder -> Res.string.block_kind_ladder
        BlockKind.Density -> Res.string.block_kind_density
    },
)

@Composable
private fun roundsName(kind: BlockKind): String = stringResource(
    when (kind) {
        BlockKind.Sets -> Res.string.block_rounds_sets
        BlockKind.Emom -> Res.string.block_rounds_emom
        BlockKind.Ladder -> Res.string.block_rounds_ladder
        BlockKind.Density -> Res.string.block_rounds_density
    },
)

/** The kinds a block can be made; one of another kind (none yet) still shows its own. */
private val offeredKinds = listOf(BlockKind.Sets, BlockKind.Emom, BlockKind.Ladder, BlockKind.Density)

/**
 * An EMOM runs no longer than the timer allows and a density block's cap no longer than
 * [DensityClock.MAX_MINUTES]; sets and ladders stop at [ProgramDraft.MAX_ROUNDS].
 */
private fun maxRounds(kind: BlockKind): Int = when (kind) {
    BlockKind.Emom -> SetDraft.MAX_MINUTES
    BlockKind.Density -> DensityClock.MAX_MINUTES
    BlockKind.Sets, BlockKind.Ladder -> ProgramDraft.MAX_ROUNDS
}

/** A density block's cap is [DensityClock.MIN_MINUTES] at the least; any other block a round. */
private fun leastRounds(kind: BlockKind): Int = if (kind == BlockKind.Density) DensityClock.MIN_MINUTES else 1

/** A superset's choices on the block sheet: none, or resting once after the round of its blocks, or after each. */
private enum class SupersetChoice(
    val rest: SupersetRest?,
) {
    Off(null),
    Shared(SupersetRest.Shared),
    Alternating(SupersetRest.Alternating),
}

/**
 * Whether a block is a superset with [offer]'s others, the block after it when in none, and how the superset rests:
 * Off (every block of it), Rest after both (or the round) or Rest after each; resting after the round, how long between
 * one block and the next (None, or a short rest to change bells). A block that could join it after its last is
 * offered as one more, up to a giant set of four.
 */
@Composable
internal fun SupersetPicker(
    offer: SupersetOffer,
    onPick: (SupersetRest?) -> Unit,
    onJoin: () -> Unit = {},
    onSwitch: (Int?) -> Unit = {},
) {
    GroupLabel(supersetTitle(offer.others))
    SegmentedPicker(
        SupersetChoice.entries,
        SupersetChoice.entries.first { it.rest == offer.rest },
        { supersetChoiceName(it, offer.size) },
        { onPick(it.rest) },
        check = false,
        // "Rest after the round" fills a phone's third of the row: it takes a second line rather than losing words.
        maxLines = 2,
    )
    Text(
        stringResource(Res.string.superset_hint),
        style = IntervalTheme.type.meta,
        color = IntervalTheme.palette.textDim,
    )
    if (offer.rest == SupersetRest.Shared) {
        GroupLabel(stringResource(Res.string.superset_switch_title))
        SegmentedPicker(
            listOf(0) + SWITCH_RESTS,
            offer.switchRest ?: 0,
            { if (it == 0) stringResource(Res.string.superset_switch_none) else formatClock(it) },
            { onSwitch(it.takeIf { seconds -> seconds > 0 }) },
            check = false,
        )
    }
    offer.join?.takeIf { offer.rest != null }?.let { join ->
        QuietTextButton(stringResource(Res.string.superset_join, exerciseName(join)), onJoin)
    }
}

@Composable
private fun supersetChoiceName(choice: SupersetChoice, size: Int): String = stringResource(
    when (choice) {
        SupersetChoice.Off -> Res.string.superset_off

        SupersetChoice.Shared ->
            if (size > MIN_SUPERSET) Res.string.superset_shared_round else Res.string.superset_shared

        SupersetChoice.Alternating -> Res.string.superset_alternating
    },
)
