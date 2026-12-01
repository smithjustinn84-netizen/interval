package dev.justinsmith.lift.ui

import androidx.compose.runtime.Composable
import dev.justinsmith.interval.timer.WeightUnit
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.interval.ui.LocalWeightUnit
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.BandColour
import dev.justinsmith.lift.domain.BandLevel
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Focus
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.Measure
import dev.justinsmith.lift.domain.Muscle
import dev.justinsmith.lift.domain.SetLog
import dev.justinsmith.lift.domain.Side
import dev.justinsmith.lift.domain.barWeight
import dev.justinsmith.lift.domain.formatWeightNumber
import dev.justinsmith.lift.domain.platesPerSide
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.band_extra_heavy
import dev.justinsmith.lift.ui.resources.band_extra_light
import dev.justinsmith.lift.ui.resources.band_heavy
import dev.justinsmith.lift.ui.resources.band_light
import dev.justinsmith.lift.ui.resources.band_medium
import dev.justinsmith.lift.ui.resources.band_unnamed
import dev.justinsmith.lift.ui.resources.bar_empty
import dev.justinsmith.lift.ui.resources.bar_plates
import dev.justinsmith.lift.ui.resources.bar_too_light
import dev.justinsmith.lift.ui.resources.bar_unloadable
import dev.justinsmith.lift.ui.resources.colour_black
import dev.justinsmith.lift.ui.resources.colour_blue
import dev.justinsmith.lift.ui.resources.colour_green
import dev.justinsmith.lift.ui.resources.colour_grey
import dev.justinsmith.lift.ui.resources.colour_orange
import dev.justinsmith.lift.ui.resources.colour_purple
import dev.justinsmith.lift.ui.resources.colour_red
import dev.justinsmith.lift.ui.resources.colour_yellow
import dev.justinsmith.lift.ui.resources.common_joined
import dev.justinsmith.lift.ui.resources.equipment_band
import dev.justinsmith.lift.ui.resources.equipment_barbell
import dev.justinsmith.lift.ui.resources.equipment_bodyweight
import dev.justinsmith.lift.ui.resources.equipment_dumbbell
import dev.justinsmith.lift.ui.resources.equipment_kettlebell
import dev.justinsmith.lift.ui.resources.equipment_mat
import dev.justinsmith.lift.ui.resources.exercise_measure_a_side
import dev.justinsmith.lift.ui.resources.focus_core
import dev.justinsmith.lift.ui.resources.focus_full_body
import dev.justinsmith.lift.ui.resources.focus_lower_body
import dev.justinsmith.lift.ui.resources.focus_upper_body
import dev.justinsmith.lift.ui.resources.load_added
import dev.justinsmith.lift.ui.resources.load_double
import dev.justinsmith.lift.ui.resources.log_added_none
import dev.justinsmith.lift.ui.resources.log_no_bar
import dev.justinsmith.lift.ui.resources.measure_reps
import dev.justinsmith.lift.ui.resources.measure_time
import dev.justinsmith.lift.ui.resources.muscle_abs
import dev.justinsmith.lift.ui.resources.muscle_adductors
import dev.justinsmith.lift.ui.resources.muscle_biceps
import dev.justinsmith.lift.ui.resources.muscle_calves
import dev.justinsmith.lift.ui.resources.muscle_chest
import dev.justinsmith.lift.ui.resources.muscle_forearms
import dev.justinsmith.lift.ui.resources.muscle_glutes
import dev.justinsmith.lift.ui.resources.muscle_hamstrings
import dev.justinsmith.lift.ui.resources.muscle_hip_flexors
import dev.justinsmith.lift.ui.resources.muscle_lats
import dev.justinsmith.lift.ui.resources.muscle_lower_back
import dev.justinsmith.lift.ui.resources.muscle_obliques
import dev.justinsmith.lift.ui.resources.muscle_quads
import dev.justinsmith.lift.ui.resources.muscle_rear_delts
import dev.justinsmith.lift.ui.resources.muscle_shoulders
import dev.justinsmith.lift.ui.resources.muscle_traps
import dev.justinsmith.lift.ui.resources.muscle_triceps
import dev.justinsmith.lift.ui.resources.muscle_upper_back
import dev.justinsmith.lift.ui.resources.plates_plus
import dev.justinsmith.lift.ui.resources.set_line
import dev.justinsmith.lift.ui.resources.set_line_added
import dev.justinsmith.lift.ui.resources.set_line_band
import dev.justinsmith.lift.ui.resources.set_line_double
import dev.justinsmith.lift.ui.resources.set_line_reps
import dev.justinsmith.lift.ui.resources.set_line_warm_up
import org.jetbrains.compose.resources.stringResource

/** A logged set in words, as [setLine] puts it, a warm-up said as one: "12 kg × 10 · Warm-up". */
@Composable
fun setLine(set: SetLog): String {
    val line = setLine(set.load, set.reps, set.side, set.seconds)
    return if (set.warmUp) {
        stringResource(
            Res.string.common_joined,
            line,
            stringResource(Res.string.set_line_warm_up),
        )
    } else {
        line
    }
}

/**
 * A set in words, by its [load]: a bell or a dumbbell "24 kg × 10", two "2 × 16 kg × 5"; a bar "62.5 kg × 3";
 * bodyweight "× 15", or "+10 kg × 6" with weight added; a band "Medium × 20"; the mat "× 10"; a hold or carry "0:45",
 * "24 kg · 0:30", "2 × 24 kg · 0:45" or "+10 kg · 0:45". A one-sided set adds its side: "24 kg × 10 · Left".
 */
@Composable
fun setLine(load: Load, reps: Int, side: Side?, seconds: Int? = null): String {
    val line = if (seconds != null) {
        heldLoadLine(load)?.let { stringResource(Res.string.common_joined, it, formatClock(seconds)) }
            ?: formatClock(seconds)
    } else {
        repsLine(load, reps)
    }
    return if (side == null) line else stringResource(Res.string.common_joined, line, sideName(side))
}

@Composable
private fun heldLoadLine(load: Load): String? = when (load) {
    is Load.Sized, is Load.Bar -> loadLine(load).takeIf { load.kg > 0 }

    is Load.Bodyweight -> if (load.kg > 0) {
        stringResource(Res.string.load_added, weightValue(load.kg, Equipment.Bodyweight))
    } else {
        null
    }

    is Load.Banded -> loadLine(load)

    Load.Mat -> null
}

@Composable
private fun repsLine(load: Load, reps: Int): String = when (load) {
    is Load.Sized -> {
        val w = weightValue(load.kg, load.equipment)
        if (load.double) {
            stringResource(
                Res.string.set_line_double,
                w,
                reps,
            )
        } else {
            stringResource(Res.string.set_line, w, reps)
        }
    }

    is Load.Bar -> stringResource(Res.string.set_line, weightValue(load.kg, Equipment.Barbell), reps)

    is Load.Bodyweight -> if (load.kg > 0) {
        stringResource(Res.string.set_line_added, weightValue(load.kg, Equipment.Bodyweight), reps)
    } else {
        stringResource(Res.string.set_line_reps, reps)
    }

    is Load.Banded -> load.band?.let { stringResource(Res.string.set_line_band, bandName(it), reps) }
        ?: stringResource(Res.string.set_line_reps, reps)

    Load.Mat -> stringResource(Res.string.set_line_reps, reps)
}

/**
 * The load alone, as Up next steps it: a bell or a dumbbell "24 kg" / "53 lb", two "2 × 16 kg", a bar "62.5 kg" /
 * "135 lb", weight added to bodyweight "+10 kg" or none, a band by name; null on the mat, or a band not yet known.
 */
@Composable
fun loadLine(load: Load): String? = when (load) {
    is Load.Sized -> if (load.double) {
        stringResource(Res.string.load_double, weightValue(load.kg, load.equipment))
    } else {
        weightValue(load.kg, load.equipment)
    }

    is Load.Bar -> weightValue(load.kg, Equipment.Barbell)

    is Load.Bodyweight -> if (load.kg > 0) {
        stringResource(Res.string.load_added, weightValue(load.kg, Equipment.Bodyweight))
    } else {
        stringResource(Res.string.log_added_none)
    }

    is Load.Banded -> load.band?.let { bandName(it) }

    Load.Mat -> null
}

/**
 * How much of a set, its load aside: "× 10", a hold "0:45", with its side when it has one: "× 10 · Left".
 */
@Composable
fun countLine(reps: Int, side: Side?, seconds: Int? = null): String {
    val line = seconds?.let(::formatClock) ?: stringResource(Res.string.set_line_reps, reps)
    return if (side == null) line else stringResource(Res.string.common_joined, line, sideName(side))
}

/**
 * The plates [totalKg] takes a side of the user's [bar] in [unit]: "20 kg bar · 20 + 1.25 a side" or
 * "45 lb bar · 45 + 2.5 a side", or that it is empty, lighter than the bar or can't be made; with no bar, where
 * to set one.
 */
@Composable
fun platesLine(totalKg: Double, bar: Double?, unit: WeightUnit = LocalWeightUnit.current): String {
    if (bar == null) return stringResource(Res.string.log_no_bar)
    val barText = weightValue(bar, Equipment.Barbell, unit)
    val plates = platesPerSide(totalKg, bar, unit)
    return when {
        barWeight(totalKg, unit) < barWeight(bar, unit) -> stringResource(Res.string.bar_too_light, barText)

        plates == null -> stringResource(Res.string.bar_unloadable, barText)

        plates.isEmpty() -> stringResource(Res.string.bar_empty, barText)

        else -> {
            var side = formatWeightNumber(plates.first())
            for (plate in plates.drop(1)) {
                side = stringResource(Res.string.plates_plus, side, formatWeightNumber(plate))
            }
            stringResource(Res.string.bar_plates, barText, side)
        }
    }
}

/** A band by the name the user gave it, or one they started with by the name its colour goes by: "Medium". */
@Composable
fun bandName(band: Band): String = band.name.ifBlank {
    band.level?.let { levelName(it) }
        ?: stringResource(Res.string.band_unnamed)
}

@Composable
private fun levelName(band: BandLevel): String = stringResource(
    when (band) {
        BandLevel.ExtraLight -> Res.string.band_extra_light
        BandLevel.Light -> Res.string.band_light
        BandLevel.Medium -> Res.string.band_medium
        BandLevel.Heavy -> Res.string.band_heavy
        BandLevel.ExtraHeavy -> Res.string.band_extra_heavy
    },
)

@Composable
fun equipmentName(equipment: Equipment): String = stringResource(
    when (equipment) {
        Equipment.Kettlebell -> Res.string.equipment_kettlebell
        Equipment.Barbell -> Res.string.equipment_barbell
        Equipment.Dumbbell -> Res.string.equipment_dumbbell
        Equipment.Bodyweight -> Res.string.equipment_bodyweight
        Equipment.Band -> Res.string.equipment_band
        Equipment.Mat -> Res.string.equipment_mat
    },
)

@Composable
fun focusName(focus: Focus): String = stringResource(
    when (focus) {
        Focus.UpperBody -> Res.string.focus_upper_body
        Focus.LowerBody -> Res.string.focus_lower_body
        Focus.Core -> Res.string.focus_core
        Focus.FullBody -> Res.string.focus_full_body
    },
)

@Composable
fun measureName(measure: Measure): String = stringResource(
    when (measure) {
        Measure.Reps -> Res.string.measure_reps
        Measure.Time -> Res.string.measure_time
    },
)

/**
 * An exercise's facts in a line: "Bodyweight · Time a side · Core". Without [equipment], for a list that is
 * already grouped by it, just "Time a side · Core".
 */
@Composable
fun exerciseFacts(exercise: Exercise, equipment: Boolean = true): String = listOfNotNull(
    if (equipment) equipmentName(exercise.equipment) else null,
    measureName(exercise.measure).let { measure ->
        if (exercise.perSide) stringResource(Res.string.exercise_measure_a_side, measure) else measure
    },
    focusName(exercise.focus),
).reduce { line, fact -> stringResource(Res.string.common_joined, line, fact) }

@Composable
fun bandColourName(colour: BandColour): String = stringResource(
    when (colour) {
        BandColour.Yellow -> Res.string.colour_yellow
        BandColour.Red -> Res.string.colour_red
        BandColour.Green -> Res.string.colour_green
        BandColour.Blue -> Res.string.colour_blue
        BandColour.Black -> Res.string.colour_black
        BandColour.Purple -> Res.string.colour_purple
        BandColour.Orange -> Res.string.colour_orange
        BandColour.Grey -> Res.string.colour_grey
    },
)

@Composable
fun muscleName(muscle: Muscle): String = stringResource(
    when (muscle) {
        Muscle.Glutes -> Res.string.muscle_glutes
        Muscle.Hamstrings -> Res.string.muscle_hamstrings
        Muscle.Quads -> Res.string.muscle_quads
        Muscle.Calves -> Res.string.muscle_calves
        Muscle.Adductors -> Res.string.muscle_adductors
        Muscle.HipFlexors -> Res.string.muscle_hip_flexors
        Muscle.LowerBack -> Res.string.muscle_lower_back
        Muscle.Abs -> Res.string.muscle_abs
        Muscle.Obliques -> Res.string.muscle_obliques
        Muscle.Lats -> Res.string.muscle_lats
        Muscle.UpperBack -> Res.string.muscle_upper_back
        Muscle.Traps -> Res.string.muscle_traps
        Muscle.Chest -> Res.string.muscle_chest
        Muscle.Shoulders -> Res.string.muscle_shoulders
        Muscle.RearDelts -> Res.string.muscle_rear_delts
        Muscle.Biceps -> Res.string.muscle_biceps
        Muscle.Triceps -> Res.string.muscle_triceps
        Muscle.Forearms -> Res.string.muscle_forearms
    },
)
