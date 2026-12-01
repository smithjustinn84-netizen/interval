package dev.justinsmith.lift.domain

import dev.justinsmith.interval.timer.POUNDS_PER_KG
import dev.justinsmith.interval.timer.WeightUnit
import kotlin.math.abs
import kotlin.math.round

/** The dumbbell sizes Lift offers in kilograms: every kilo to 10, then every 2.5 to 50, as a rack runs. */
val standardDumbbells: List<Double> =
    (1..SMALL_DUMBBELLS).map { it.toDouble() } + (1..LARGE_DUMBBELLS).map { SMALL_DUMBBELLS + it * LARGE_DUMBBELL_STEP }

/** The dumbbell sizes Lift offers in pounds: every 5 lb to 100. */
val standardDumbbellsLb: List<Double> = (1..DUMBBELLS_LB).map { it * DUMBBELL_LB_STEP }

private const val SMALL_DUMBBELLS = 10
private const val LARGE_DUMBBELLS = 16
private const val LARGE_DUMBBELL_STEP = 2.5
private const val DUMBBELLS_LB = 20
private const val DUMBBELL_LB_STEP = 5.0
private const val HALF_POUNDS = 2.0

/** The sizes dumbbells come in for someone who counts in [unit], in kilograms as they are kept, lightest first. */
fun dumbbellSizes(unit: WeightUnit): List<Double> = when (unit) {
    WeightUnit.Kg -> standardDumbbells
    WeightUnit.Lb -> standardDumbbellsLb.map(::lbToKg)
}

/** The dumbbell a lift starts at with no history, and the one a curl or a raise does. */
const val DEFAULT_DUMBBELL_KG = 10.0
const val LIGHT_DUMBBELL_KG = 5.0

/** The dumbbell lifts that start light: the small muscles of the arm and shoulder, worked alone. */
private val lightDumbbellLifts = setOf<Exercise>(BuiltInExercise.DumbbellCurl, BuiltInExercise.DumbbellLateralRaise)

/**
 * The dumbbell [exercise] starts at with no history: of those [owned] (with none said, of [standardDumbbells]) the
 * one nearest [DEFAULT_DUMBBELL_KG], or [LIGHT_DUMBBELL_KG] for a curl or a raise, the lighter of two as near.
 */
fun startingDumbbellKg(exercise: Exercise, owned: List<Double> = emptyList()): Double {
    val target = if (exercise in lightDumbbellLifts) LIGHT_DUMBBELL_KG else DEFAULT_DUMBBELL_KG
    return owned.ifEmpty { standardDumbbells }.sorted().minBy { abs(it - target) }
}

/**
 * A dumbbell's weight [kg] shown in [unit]: in [WeightUnit.Lb] to the nearest half pound, so every size of
 * [standardDumbbellsLb] reads as itself.
 */
fun dumbbellWeight(kg: Double, unit: WeightUnit): Double = when (unit) {
    WeightUnit.Kg -> kg
    WeightUnit.Lb -> round(kg * POUNDS_PER_KG * HALF_POUNDS) / HALF_POUNDS
}
