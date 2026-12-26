package dev.justinsmith.lift.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.ui.Choice
import dev.justinsmith.interval.ui.ChoiceRow
import dev.justinsmith.interval.ui.GroupLabel
import dev.justinsmith.interval.ui.IntervalTheme
import dev.justinsmith.interval.ui.ListCard
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.interval.ui.Spacing
import dev.justinsmith.interval.ui.ToggleRow
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.DEFAULT_BAR_KG
import dev.justinsmith.lift.domain.Doubles
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.displayWeight
import dev.justinsmith.lift.domain.dumbbellSizes
import dev.justinsmith.lift.domain.formatWeightNumber
import dev.justinsmith.lift.domain.stepped
import dev.justinsmith.lift.domain.steppedBand
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.common_joined
import dev.justinsmith.lift.ui.resources.load_last_time
import dev.justinsmith.lift.ui.resources.load_more_sizes
import dev.justinsmith.lift.ui.resources.load_set_weight
import dev.justinsmith.lift.ui.resources.log_added
import dev.justinsmith.lift.ui.resources.log_added_none
import dev.justinsmith.lift.ui.resources.log_band
import dev.justinsmith.lift.ui.resources.log_bar_weight
import dev.justinsmith.lift.ui.resources.log_bell
import dev.justinsmith.lift.ui.resources.log_dumbbell
import dev.justinsmith.lift.ui.resources.log_heavier
import dev.justinsmith.lift.ui.resources.log_lighter
import dev.justinsmith.lift.ui.resources.log_no_bells
import dev.justinsmith.lift.ui.resources.log_no_dumbbells
import org.jetbrains.compose.resources.stringResource

/**
 * The load [exercise] takes: a bell (or two, when [double]), a dumbbell (or two), the total on the user's [bar],
 * weight added to bodyweight, a band, or nothing on the mat. [kg] is the bell, the dumbbell, the total or the weight
 * added, [band] the band, each among [bells], [dumbbells] and [bands]. With [lastTime], a plan's load, it can also
 * be left to what was used last time: null. Without [ownsBells] a hint says where to add them, and with no
 * [dumbbells] said every size dumbbells come in shows, with where to say which are owned. A [hint] is said right
 * under the loads.
 */
@Composable
fun LoadPicker(
    exercise: Exercise,
    double: Boolean,
    kg: Double?,
    band: Band?,
    bells: List<Double>,
    bands: List<Band>,
    onKg: (Double?) -> Unit,
    onBand: (Band?) -> Unit,
    onDouble: () -> Unit,
    modifier: Modifier = Modifier,
    lastTime: Boolean = false,
    ownsBells: Boolean = true,
    bar: Double? = null,
    dumbbells: List<Double> = emptyList(),
    hint: String? = null,
) {
    val nothing: List<Nothing?> = if (lastTime) listOf(null) else emptyList()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space8)) {
        when (exercise.equipment) {
            Equipment.Kettlebell -> SizedChoices(exercise, double, kg, nothing + bells, onKg, onDouble, ownsBells, hint)

            Equipment.Dumbbell -> {
                val sizes = dumbbells.ifEmpty { dumbbellSizes(LocalWeightUnit.current) }
                SizedChoices(exercise, double, kg, nothing + sizes, onKg, onDouble, dumbbells.isNotEmpty(), hint)
            }

            Equipment.Barbell -> BarChoices(kg, bar, lastTime, onKg)

            Equipment.Bodyweight -> AddedChoices(kg, nothing + listOf(0.0) + bells, onKg)

            Equipment.Band -> {
                GroupLabel(stringResource(Res.string.log_band))
                // The band picked, as it now stands: renamed since, it shows by its new name.
                val picked = band?.let { b -> bands.firstOrNull { it.id == b.id } ?: b }
                val last = stringResource(Res.string.load_last_time)
                if (!lastTime && picked != null) {
                    LoadStepper(
                        bandName(picked),
                        canLower = steppedBand(picked, -1, bands) != null,
                        canRaise = steppedBand(picked, 1, bands) != null,
                        onStep = { step -> steppedBand(picked, step, bands)?.let(onBand) },
                    )
                }
                ChoiceRow(nothing + bands, picked, { it?.let { b -> bandName(b) } ?: last }, onBand)
            }

            Equipment.Mat -> Unit
        }
        // A bell's or a dumbbell's is said right under its sizes, before two of them is asked.
        if (exercise.equipment != Equipment.Kettlebell &&
            exercise.equipment != Equipment.Dumbbell
        ) {
            hint?.let { Hint(it) }
        }
    }
}

/** A line under the loads on what they are, such as what picking last time does. */
@Composable
private fun Hint(text: String) {
    Text(text, style = IntervalTheme.type.meta, color = IntervalTheme.palette.textDim)
}

/**
 * A bell, or a dumbbell, to pick among [options] (null for last time), two of it when [double], and without
 * [owns] where to say which are owned.
 */
@Composable
private fun SizedChoices(
    exercise: Exercise,
    double: Boolean,
    kg: Double?,
    options: List<Double?>,
    onKg: (Double?) -> Unit,
    onDouble: () -> Unit,
    owns: Boolean,
    hint: String?,
) {
    val dumbbell = exercise.equipment == Equipment.Dumbbell
    val unit = LocalWeightUnit.current
    val last = stringResource(Res.string.load_last_time)
    // The unit once, over the numbers, rather than on every one.
    val name = stringResource(if (dumbbell) Res.string.log_dumbbell else Res.string.log_bell)
    GroupLabel(stringResource(Res.string.common_joined, name, unitLabel(unit)))
    // Every size there is, before any is said to be owned, is a wall of numbers: the usual ones, then the rest.
    var all by rememberSaveable { mutableStateOf(false) }
    val short = remember(options, kg, unit) {
        if (options.size <=
            MANY_SIZES
        ) {
            options
        } else {
            options.filter { it == null || it == kg || usual(it, dumbbell, unit) }
        }
    }
    val shown = if (all) options else short
    ChoiceRow(
        shown,
        kg,
        { it?.let { size -> sizeNumber(size, exercise.equipment, unit) } ?: last },
        onKg,
        more = if (short.size < options.size && !all) {
            {
                Choice(
                    stringResource(Res.string.load_more_sizes),
                    selected = false,
                    onClick = { all = true },
                    role = Role.Button,
                )
            }
        } else {
            null
        },
    )
    hint?.let { Hint(it) }
    if (!owns) {
        Text(
            stringResource(if (dumbbell) Res.string.log_no_dumbbells else Res.string.log_no_bells),
            style = IntervalTheme.type.meta,
            color = IntervalTheme.palette.textDim,
        )
    }
    if (exercise.doubles == Doubles.Optional) {
        ListCard {
            ToggleRow(doubleLabel(exercise.equipment), null, checked = double, onToggle = onDouble)
        }
    }
}

/** Whether [kg] is a size most lifts are done with: every 4 kg from 8, or a [dumbbell] in pounds every 10 of them. */
private fun usual(kg: Double, dumbbell: Boolean, unit: WeightUnit): Boolean = if (dumbbell && unit == WeightUnit.Lb) {
    displayWeight(kg, Equipment.Dumbbell, unit) % USUAL_LB_STEP == 0.0
} else {
    kg in USUAL_KG
}

/** More sizes than this are two rows and more of a phone's sheet. */
private const val MANY_SIZES = 12

private val USUAL_KG = setOf(8.0, 12.0, 16.0, 20.0, 24.0, 28.0, 32.0)
private const val USUAL_LB_STEP = 10.0

/** A bell's or a dumbbell's bare weight number in [unit], for a chip: "16", "35", "12.5". */
private fun sizeNumber(kg: Double, equipment: Equipment, unit: WeightUnit): String =
    formatWeightNumber(displayWeight(kg, equipment, unit))

/** Weight added to bodyweight, among [options]: none (0), a bell's weight, or null for last time. */
@Composable
private fun AddedChoices(kg: Double?, options: List<Double?>, onKg: (Double?) -> Unit) {
    val last = stringResource(Res.string.load_last_time)
    val none = stringResource(Res.string.log_added_none)
    GroupLabel(stringResource(Res.string.log_added))
    ChoiceRow(options, kg, { option -> option?.let { if (it == 0.0) none else bellNumber(it) } ?: last }, onKg)
}

/**
 * The total on the bar, in steps of the active weight unit from the empty [bar] up, and the plates a side it takes.
 * For a plan ([lastTime]) it can be left to last time (a null [kg]) instead.
 */
@Composable
private fun BarChoices(kg: Double?, bar: Double?, lastTime: Boolean, onKg: (Double?) -> Unit) {
    GroupLabel(stringResource(Res.string.log_bar_weight))
    if (lastTime) {
        val last = stringResource(Res.string.load_last_time)
        val set = stringResource(Res.string.load_set_weight)
        ChoiceRow(listOf(false, true), kg != null, { if (it) set else last }, { named ->
            onKg(if (named) kg ?: bar ?: DEFAULT_BAR_KG else null)
        })
    }
    if (kg == null) return
    val unit = LocalWeightUnit.current
    val load = Load.Bar(kg)
    val stepped = { step: Int -> load.stepped(step, emptyList(), bar, emptyList(), unit) }
    LoadStepper(
        weightValue(kg, Equipment.Barbell, unit),
        canLower = stepped(-1) != null,
        canRaise = stepped(1) != null,
        onStep = { step -> stepped(step)?.let { onKg(it.kg) } },
        note = platesLine(kg, bar, unit),
    )
    BarbellDiagram(kg, bar ?: DEFAULT_BAR_KG, unit = unit)
}

/**
 * A load, large ([compact]: a tile's number), with Lighter and Heavier that repeat while held, each [onStep] a
 * step down or up; under it a [note], such as the plates a side.
 */
@Composable
fun LoadStepper(
    value: String,
    canLower: Boolean,
    canRaise: Boolean,
    onStep: (Int) -> Unit,
    modifier: Modifier = Modifier,
    note: String? = null,
    compact: Boolean = false,
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.space4)) {
        Stepper(
            value,
            fewer = stringResource(Res.string.log_lighter),
            more = stringResource(Res.string.log_heavier),
            canLower = canLower,
            canRaise = canRaise,
            onStep = onStep,
            compact = compact,
        )
        note?.let { Text(it, style = IntervalTheme.type.meta, color = IntervalTheme.palette.textDim) }
    }
}
