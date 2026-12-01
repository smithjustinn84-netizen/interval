package dev.justinsmith.lift.ui

import dev.justinsmith.core.resources.Res
import dev.justinsmith.core.resources.ic_equip_bands
import dev.justinsmith.core.resources.ic_equip_barbell
import dev.justinsmith.core.resources.ic_equip_bodyweight
import dev.justinsmith.core.resources.ic_equip_double_kb
import dev.justinsmith.core.resources.ic_equip_dumbbell
import dev.justinsmith.core.resources.ic_equip_kettlebell
import dev.justinsmith.core.resources.ic_equip_mat
import dev.justinsmith.core.resources.ic_equip_pullup_bar
import dev.justinsmith.core.resources.ic_pattern_carry
import dev.justinsmith.core.resources.ic_pattern_core
import dev.justinsmith.core.resources.ic_pattern_getup
import dev.justinsmith.core.resources.ic_pattern_hinge
import dev.justinsmith.core.resources.ic_pattern_lunge
import dev.justinsmith.core.resources.ic_pattern_press
import dev.justinsmith.core.resources.ic_pattern_pull
import dev.justinsmith.core.resources.ic_pattern_squat
import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.domain.Doubles
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Exercise
import dev.justinsmith.lift.domain.Pattern
import dev.justinsmith.lift.domain.movement
import org.jetbrains.compose.resources.DrawableResource

/** The vector glyph for each kind of [Equipment]. */
fun Equipment.iconRes(doubleBell: Boolean = false): DrawableResource = when (this) {
    Equipment.Kettlebell -> if (doubleBell) Res.drawable.ic_equip_double_kb else Res.drawable.ic_equip_kettlebell
    Equipment.Barbell -> Res.drawable.ic_equip_barbell
    Equipment.Dumbbell -> Res.drawable.ic_equip_dumbbell
    Equipment.Bodyweight -> Res.drawable.ic_equip_bodyweight
    Equipment.Band -> Res.drawable.ic_equip_bands
    Equipment.Mat -> Res.drawable.ic_equip_mat
}

/** The vector glyph for a movement [Pattern], or null for [Pattern.Other] so it falls back to equipment. */
fun Pattern.iconRes(): DrawableResource? = when (this) {
    Pattern.Hinge -> Res.drawable.ic_pattern_hinge
    Pattern.Squat -> Res.drawable.ic_pattern_squat
    Pattern.Lunge -> Res.drawable.ic_pattern_lunge
    Pattern.Press -> Res.drawable.ic_pattern_press
    Pattern.Pull -> Res.drawable.ic_pattern_pull
    Pattern.Carry -> Res.drawable.ic_pattern_carry
    Pattern.GetUp -> Res.drawable.ic_pattern_getup
    Pattern.Core -> Res.drawable.ic_pattern_core
    Pattern.Other -> null
}

/**
 * The leading vector glyph for an [Exercise]: pull-up bar for pull-ups/chin-ups, its movement pattern when one
 * exists, otherwise its equipment glyph (doubled for always-paired or double-bell kettlebell lifts).
 */
fun Exercise.iconRes(doubleBell: Boolean = false): DrawableResource = when (this) {
    BuiltInExercise.PullUp, BuiltInExercise.ChinUp -> Res.drawable.ic_equip_pullup_bar

    is BuiltInExercise -> movement.pattern.iconRes()
        ?: equipment.iconRes(doubleBell = doubleBell || doubles == Doubles.Always)

    else -> equipment.iconRes(doubleBell = doubleBell || doubles == Doubles.Always)
}
