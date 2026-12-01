package dev.justinsmith.lift.ui

import androidx.compose.runtime.Composable
import dev.justinsmith.interval.timer.formatClock
import dev.justinsmith.lift.domain.Band
import dev.justinsmith.lift.domain.Block
import dev.justinsmith.lift.domain.BlockKind
import dev.justinsmith.lift.domain.Equipment
import dev.justinsmith.lift.domain.Load
import dev.justinsmith.lift.domain.Measure
import dev.justinsmith.lift.domain.Program
import dev.justinsmith.lift.domain.ProgramDay
import dev.justinsmith.lift.domain.ProgramId
import dev.justinsmith.lift.domain.ProgramKey
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.block_density
import dev.justinsmith.lift.ui.resources.block_emom
import dev.justinsmith.lift.ui.resources.block_hold
import dev.justinsmith.lift.ui.resources.block_hold_sided
import dev.justinsmith.lift.ui.resources.block_in_range
import dev.justinsmith.lift.ui.resources.block_ladder
import dev.justinsmith.lift.ui.resources.block_ladder_sided
import dev.justinsmith.lift.ui.resources.block_rest
import dev.justinsmith.lift.ui.resources.block_sets
import dev.justinsmith.lift.ui.resources.block_sets_sided
import dev.justinsmith.lift.ui.resources.common_joined
import dev.justinsmith.lift.ui.resources.load_added
import dev.justinsmith.lift.ui.resources.log_added_none
import dev.justinsmith.lift.ui.resources.program_abf_for
import dev.justinsmith.lift.ui.resources.program_abf_name
import dev.justinsmith.lift.ui.resources.program_abf_summary
import dev.justinsmith.lift.ui.resources.program_band_basics_for
import dev.justinsmith.lift.ui.resources.program_band_basics_name
import dev.justinsmith.lift.ui.resources.program_band_basics_summary
import dev.justinsmith.lift.ui.resources.program_bands_bells_for
import dev.justinsmith.lift.ui.resources.program_bands_bells_name
import dev.justinsmith.lift.ui.resources.program_bands_bells_summary
import dev.justinsmith.lift.ui.resources.program_bar_and_dumbbells_for
import dev.justinsmith.lift.ui.resources.program_bar_and_dumbbells_name
import dev.justinsmith.lift.ui.resources.program_bar_and_dumbbells_summary
import dev.justinsmith.lift.ui.resources.program_beginner_full_body_for
import dev.justinsmith.lift.ui.resources.program_beginner_full_body_name
import dev.justinsmith.lift.ui.resources.program_beginner_full_body_summary
import dev.justinsmith.lift.ui.resources.program_bells_bodyweight_name
import dev.justinsmith.lift.ui.resources.program_bells_bodyweight_summary
import dev.justinsmith.lift.ui.resources.program_bjj_kettlebell_for
import dev.justinsmith.lift.ui.resources.program_bjj_kettlebell_name
import dev.justinsmith.lift.ui.resources.program_bjj_kettlebell_summary
import dev.justinsmith.lift.ui.resources.program_bjj_one_bell_for
import dev.justinsmith.lift.ui.resources.program_bjj_one_bell_name
import dev.justinsmith.lift.ui.resources.program_bjj_one_bell_summary
import dev.justinsmith.lift.ui.resources.program_bodyweight_basics_for
import dev.justinsmith.lift.ui.resources.program_bodyweight_basics_name
import dev.justinsmith.lift.ui.resources.program_bodyweight_basics_summary
import dev.justinsmith.lift.ui.resources.program_bodyweight_emom_name
import dev.justinsmith.lift.ui.resources.program_bodyweight_emom_summary
import dev.justinsmith.lift.ui.resources.program_bodyweight_floor_for
import dev.justinsmith.lift.ui.resources.program_bodyweight_floor_name
import dev.justinsmith.lift.ui.resources.program_bodyweight_floor_summary
import dev.justinsmith.lift.ui.resources.program_clean_press_name
import dev.justinsmith.lift.ui.resources.program_clean_press_summary
import dev.justinsmith.lift.ui.resources.program_core_mat_name
import dev.justinsmith.lift.ui.resources.program_core_mat_summary
import dev.justinsmith.lift.ui.resources.program_countdown_name
import dev.justinsmith.lift.ui.resources.program_countdown_summary
import dev.justinsmith.lift.ui.resources.program_daily_name
import dev.justinsmith.lift.ui.resources.program_daily_summary
import dev.justinsmith.lift.ui.resources.program_day
import dev.justinsmith.lift.ui.resources.program_days_a_week
import dev.justinsmith.lift.ui.resources.program_days_count
import dev.justinsmith.lift.ui.resources.program_dumbbell_full_body_for
import dev.justinsmith.lift.ui.resources.program_dumbbell_full_body_name
import dev.justinsmith.lift.ui.resources.program_dumbbell_full_body_summary
import dev.justinsmith.lift.ui.resources.program_dumbbell_upper_lower_for
import dev.justinsmith.lift.ui.resources.program_dumbbell_upper_lower_name
import dev.justinsmith.lift.ui.resources.program_dumbbell_upper_lower_summary
import dev.justinsmith.lift.ui.resources.program_easy_strength_for
import dev.justinsmith.lift.ui.resources.program_easy_strength_name
import dev.justinsmith.lift.ui.resources.program_easy_strength_summary
import dev.justinsmith.lift.ui.resources.program_estimate
import dev.justinsmith.lift.ui.resources.program_estimate_range
import dev.justinsmith.lift.ui.resources.program_fifteen_minute_name
import dev.justinsmith.lift.ui.resources.program_fifteen_minute_summary
import dev.justinsmith.lift.ui.resources.program_first_hundred_for
import dev.justinsmith.lift.ui.resources.program_first_hundred_name
import dev.justinsmith.lift.ui.resources.program_first_hundred_summary
import dev.justinsmith.lift.ui.resources.program_five_by_five_for
import dev.justinsmith.lift.ui.resources.program_five_by_five_name
import dev.justinsmith.lift.ui.resources.program_five_by_five_summary
import dev.justinsmith.lift.ui.resources.program_foundations_for
import dev.justinsmith.lift.ui.resources.program_foundations_name
import dev.justinsmith.lift.ui.resources.program_foundations_summary
import dev.justinsmith.lift.ui.resources.program_functional_all_rounder_for
import dev.justinsmith.lift.ui.resources.program_functional_all_rounder_name
import dev.justinsmith.lift.ui.resources.program_functional_all_rounder_summary
import dev.justinsmith.lift.ui.resources.program_functional_basics_for
import dev.justinsmith.lift.ui.resources.program_functional_basics_name
import dev.justinsmith.lift.ui.resources.program_functional_basics_summary
import dev.justinsmith.lift.ui.resources.program_get_up_practice_name
import dev.justinsmith.lift.ui.resources.program_get_up_practice_summary
import dev.justinsmith.lift.ui.resources.program_goblet_row_for
import dev.justinsmith.lift.ui.resources.program_goblet_row_name
import dev.justinsmith.lift.ui.resources.program_goblet_row_summary
import dev.justinsmith.lift.ui.resources.program_grappler_strength_name
import dev.justinsmith.lift.ui.resources.program_grappler_strength_summary
import dev.justinsmith.lift.ui.resources.program_grip_pull_name
import dev.justinsmith.lift.ui.resources.program_grip_pull_summary
import dev.justinsmith.lift.ui.resources.program_iron_cardio_for
import dev.justinsmith.lift.ui.resources.program_iron_cardio_name
import dev.justinsmith.lift.ui.resources.program_iron_cardio_summary
import dev.justinsmith.lift.ui.resources.program_ladders_name
import dev.justinsmith.lift.ui.resources.program_ladders_summary
import dev.justinsmith.lift.ui.resources.program_long_cycle_name
import dev.justinsmith.lift.ui.resources.program_long_cycle_summary
import dev.justinsmith.lift.ui.resources.program_olympic_foundations_for
import dev.justinsmith.lift.ui.resources.program_olympic_foundations_name
import dev.justinsmith.lift.ui.resources.program_olympic_foundations_summary
import dev.justinsmith.lift.ui.resources.program_one_stop_shop_name
import dev.justinsmith.lift.ui.resources.program_one_stop_shop_summary
import dev.justinsmith.lift.ui.resources.program_program_minimum_name
import dev.justinsmith.lift.ui.resources.program_program_minimum_summary
import dev.justinsmith.lift.ui.resources.program_rite_of_passage_for
import dev.justinsmith.lift.ui.resources.program_rite_of_passage_name
import dev.justinsmith.lift.ui.resources.program_rite_of_passage_summary
import dev.justinsmith.lift.ui.resources.program_rounds_name
import dev.justinsmith.lift.ui.resources.program_rounds_summary
import dev.justinsmith.lift.ui.resources.program_schedule
import dev.justinsmith.lift.ui.resources.program_schedule_days
import dev.justinsmith.lift.ui.resources.program_shoulder_armor_for
import dev.justinsmith.lift.ui.resources.program_shoulder_armor_name
import dev.justinsmith.lift.ui.resources.program_shoulder_armor_summary
import dev.justinsmith.lift.ui.resources.program_simple_sinister_for
import dev.justinsmith.lift.ui.resources.program_simple_sinister_name
import dev.justinsmith.lift.ui.resources.program_simple_sinister_summary
import dev.justinsmith.lift.ui.resources.program_snatch_test_name
import dev.justinsmith.lift.ui.resources.program_snatch_test_summary
import dev.justinsmith.lift.ui.resources.program_strong_for_life_name
import dev.justinsmith.lift.ui.resources.program_strong_for_life_summary
import dev.justinsmith.lift.ui.resources.program_ten_thousand_for
import dev.justinsmith.lift.ui.resources.program_ten_thousand_name
import dev.justinsmith.lift.ui.resources.program_ten_thousand_summary
import dev.justinsmith.lift.ui.resources.program_weeks
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** A program's name: "Press ladders 1-2-3", or the one its maker gave it. */
@Composable
fun programName(program: Program): String = when (val key = program.key) {
    is ProgramKey.BuiltIn -> programName(key.id)
    is ProgramKey.Custom -> program.name.orEmpty()
    is ProgramKey.Test -> testName(key.id)
}

/** Where a program day falls in its program: "Day 4 of 40 · week 2". */
@Composable
fun programDayLine(day: ProgramDay): String =
    stringResource(Res.string.program_day, day.number, day.program.totalDays, day.week)

/** The lifts a program day does, in its order: "Two-hand swing · Press · Two bells". */
@Composable
fun programDayLifts(day: ProgramDay): String = day.blocks
    .map { liftName(it.exercise, it.double) }
    .distinct()
    .reduceOrNull { line, lift -> stringResource(Res.string.common_joined, line, lift) }
    .orEmpty()

/** About how long a day takes: "about 20 min". */
@Composable
fun estimateLine(minutes: Int): String = stringResource(Res.string.program_estimate, minutes)

/** About how long a program's days take: "about 20–35 min", or as one day's when they all take the same. */
@Composable
fun estimateLine(minutes: IntRange): String = if (minutes.first == minutes.last) {
    estimateLine(minutes.first)
} else {
    stringResource(Res.string.program_estimate_range, minutes.first, minutes.last)
}

/** A built-in program's name. */
@Composable
fun programName(id: ProgramId): String = stringResource(
    when (id) {
        ProgramId.DailySwingsGetUps -> Res.string.program_daily_name
        ProgramId.PressLadders -> Res.string.program_ladders_name
        ProgramId.CleanPressEmom -> Res.string.program_clean_press_name
        ProgramId.GobletSquatRow -> Res.string.program_goblet_row_name
        ProgramId.EasyStrength -> Res.string.program_easy_strength_name
        ProgramId.ArmorBuildingFormula -> Res.string.program_abf_name
        ProgramId.TenThousandSwings -> Res.string.program_ten_thousand_name
        ProgramId.SwingSquatCountdown -> Res.string.program_countdown_name
        ProgramId.OneStopShop -> Res.string.program_one_stop_shop_name
        ProgramId.StrongForLife -> Res.string.program_strong_for_life_name
        ProgramId.SimpleAndSinister -> Res.string.program_simple_sinister_name
        ProgramId.ProgramMinimum -> Res.string.program_program_minimum_name
        ProgramId.RiteOfPassage -> Res.string.program_rite_of_passage_name
        ProgramId.IronCardio -> Res.string.program_iron_cardio_name
        ProgramId.SnatchTestPrep -> Res.string.program_snatch_test_name
        ProgramId.LongCycleEmom -> Res.string.program_long_cycle_name
        ProgramId.FifteenMinuteKettlebell -> Res.string.program_fifteen_minute_name
        ProgramId.GrapplerStrength -> Res.string.program_grappler_strength_name
        ProgramId.RoundConditioning -> Res.string.program_rounds_name
        ProgramId.GripAndPull -> Res.string.program_grip_pull_name
        ProgramId.ShoulderArmor -> Res.string.program_shoulder_armor_name
        ProgramId.BjjKettlebell -> Res.string.program_bjj_kettlebell_name
        ProgramId.BjjOneBell -> Res.string.program_bjj_one_bell_name
        ProgramId.KettlebellFoundations -> Res.string.program_foundations_name
        ProgramId.FirstHundredSwings -> Res.string.program_first_hundred_name
        ProgramId.BeginnerFullBody -> Res.string.program_beginner_full_body_name
        ProgramId.GetUpPractice -> Res.string.program_get_up_practice_name
        ProgramId.BodyweightBasics -> Res.string.program_bodyweight_basics_name
        ProgramId.BodyweightFloor -> Res.string.program_bodyweight_floor_name
        ProgramId.BodyweightEmom -> Res.string.program_bodyweight_emom_name
        ProgramId.BellsAndBodyweight -> Res.string.program_bells_bodyweight_name
        ProgramId.BandsAndBells -> Res.string.program_bands_bells_name
        ProgramId.BandBasics -> Res.string.program_band_basics_name
        ProgramId.CoreOnTheMat -> Res.string.program_core_mat_name
        ProgramId.OlympicFoundations -> Res.string.program_olympic_foundations_name
        ProgramId.BarbellFiveByFive -> Res.string.program_five_by_five_name
        ProgramId.DumbbellFullBody -> Res.string.program_dumbbell_full_body_name
        ProgramId.DumbbellUpperLower -> Res.string.program_dumbbell_upper_lower_name
        ProgramId.BarbellAndDumbbells -> Res.string.program_bar_and_dumbbells_name
        ProgramId.FunctionalBasics -> Res.string.program_functional_basics_name
        ProgramId.FunctionalAllRounder -> Res.string.program_functional_all_rounder_name
    },
)

/**
 * Who a built-in on offer is for, in a line: "For grapplers with one bell". Null for one the user made, a test, or a
 * built-in no longer offered, which is chosen by nobody new.
 */
@Composable
fun programFor(program: Program): String? {
    val id = (program.key as? ProgramKey.BuiltIn)?.id ?: return null
    val words = when (id) {
        ProgramId.GobletSquatRow -> Res.string.program_goblet_row_for
        ProgramId.EasyStrength -> Res.string.program_easy_strength_for
        ProgramId.ArmorBuildingFormula -> Res.string.program_abf_for
        ProgramId.TenThousandSwings -> Res.string.program_ten_thousand_for
        ProgramId.SimpleAndSinister -> Res.string.program_simple_sinister_for
        ProgramId.RiteOfPassage -> Res.string.program_rite_of_passage_for
        ProgramId.IronCardio -> Res.string.program_iron_cardio_for
        ProgramId.ShoulderArmor -> Res.string.program_shoulder_armor_for
        ProgramId.BjjKettlebell -> Res.string.program_bjj_kettlebell_for
        ProgramId.BjjOneBell -> Res.string.program_bjj_one_bell_for
        ProgramId.KettlebellFoundations -> Res.string.program_foundations_for
        ProgramId.FirstHundredSwings -> Res.string.program_first_hundred_for
        ProgramId.BeginnerFullBody -> Res.string.program_beginner_full_body_for
        ProgramId.BodyweightBasics -> Res.string.program_bodyweight_basics_for
        ProgramId.BodyweightFloor -> Res.string.program_bodyweight_floor_for
        ProgramId.BandsAndBells -> Res.string.program_bands_bells_for
        ProgramId.BandBasics -> Res.string.program_band_basics_for
        ProgramId.OlympicFoundations -> Res.string.program_olympic_foundations_for
        ProgramId.BarbellFiveByFive -> Res.string.program_five_by_five_for
        ProgramId.DumbbellFullBody -> Res.string.program_dumbbell_full_body_for
        ProgramId.DumbbellUpperLower -> Res.string.program_dumbbell_upper_lower_for
        ProgramId.BarbellAndDumbbells -> Res.string.program_bar_and_dumbbells_for
        ProgramId.FunctionalBasics -> Res.string.program_functional_basics_for
        ProgramId.FunctionalAllRounder -> Res.string.program_functional_all_rounder_for
        else -> null
    }
    return words?.let { stringResource(it) }
}

/**
 * What a program asks for and its schedule, in a line: "3 sets of 10 of each · 2 days a week for 4 weeks"; for
 * one the user made, its days and schedule: "2 days · 3 a week for 6 weeks". The schedule is the program's own
 * numbers, so the words can't drift from them.
 */
@Composable
fun programSummary(program: Program): String = when (val key = program.key) {
    is ProgramKey.BuiltIn -> stringResource(
        Res.string.common_joined,
        programAbout(key.id),
        pluralStringResource(Res.plurals.program_schedule_days, program.weeks, program.weeks, program.daysPerWeek),
    )

    is ProgramKey.Custom -> stringResource(
        Res.string.common_joined,
        pluralStringResource(Res.plurals.program_days_count, program.days.size, program.days.size),
        pluralStringResource(Res.plurals.program_schedule, program.weeks, program.weeks, program.daysPerWeek),
    )

    is ProgramKey.Test -> testProtocol(key.id)
}

/**
 * What a program asks for alone, without its schedule, for a list that leads with [programFacts]: a built-in's
 * lifts in a sentence, the count of days of one the user made.
 */
@Composable
fun programAbout(program: Program): String = when (val key = program.key) {
    is ProgramKey.BuiltIn -> programAbout(key.id)
    is ProgramKey.Custom -> pluralStringResource(Res.plurals.program_days_count, program.days.size, program.days.size)
    is ProgramKey.Test -> testProtocol(key.id)
}

/** What a list is chosen from by: "3 days a week · 4 weeks · about 15–20 min", a day taking [minutes]. */
@Composable
fun programFacts(program: Program, minutes: IntRange): String = listOf(
    pluralStringResource(Res.plurals.program_days_a_week, program.daysPerWeek, program.daysPerWeek),
    pluralStringResource(Res.plurals.program_weeks, program.weeks, program.weeks),
    estimateLine(minutes),
).reduce { joined, part -> stringResource(Res.string.common_joined, joined, part) }

@Composable
private fun programAbout(id: ProgramId): String = stringResource(
    when (id) {
        ProgramId.DailySwingsGetUps -> Res.string.program_daily_summary
        ProgramId.PressLadders -> Res.string.program_ladders_summary
        ProgramId.CleanPressEmom -> Res.string.program_clean_press_summary
        ProgramId.GobletSquatRow -> Res.string.program_goblet_row_summary
        ProgramId.EasyStrength -> Res.string.program_easy_strength_summary
        ProgramId.ArmorBuildingFormula -> Res.string.program_abf_summary
        ProgramId.TenThousandSwings -> Res.string.program_ten_thousand_summary
        ProgramId.SwingSquatCountdown -> Res.string.program_countdown_summary
        ProgramId.OneStopShop -> Res.string.program_one_stop_shop_summary
        ProgramId.StrongForLife -> Res.string.program_strong_for_life_summary
        ProgramId.SimpleAndSinister -> Res.string.program_simple_sinister_summary
        ProgramId.ProgramMinimum -> Res.string.program_program_minimum_summary
        ProgramId.RiteOfPassage -> Res.string.program_rite_of_passage_summary
        ProgramId.IronCardio -> Res.string.program_iron_cardio_summary
        ProgramId.SnatchTestPrep -> Res.string.program_snatch_test_summary
        ProgramId.LongCycleEmom -> Res.string.program_long_cycle_summary
        ProgramId.FifteenMinuteKettlebell -> Res.string.program_fifteen_minute_summary
        ProgramId.GrapplerStrength -> Res.string.program_grappler_strength_summary
        ProgramId.RoundConditioning -> Res.string.program_rounds_summary
        ProgramId.GripAndPull -> Res.string.program_grip_pull_summary
        ProgramId.ShoulderArmor -> Res.string.program_shoulder_armor_summary
        ProgramId.BjjKettlebell -> Res.string.program_bjj_kettlebell_summary
        ProgramId.BjjOneBell -> Res.string.program_bjj_one_bell_summary
        ProgramId.KettlebellFoundations -> Res.string.program_foundations_summary
        ProgramId.FirstHundredSwings -> Res.string.program_first_hundred_summary
        ProgramId.BeginnerFullBody -> Res.string.program_beginner_full_body_summary
        ProgramId.GetUpPractice -> Res.string.program_get_up_practice_summary
        ProgramId.BodyweightBasics -> Res.string.program_bodyweight_basics_summary
        ProgramId.BodyweightFloor -> Res.string.program_bodyweight_floor_summary
        ProgramId.BodyweightEmom -> Res.string.program_bodyweight_emom_summary
        ProgramId.BellsAndBodyweight -> Res.string.program_bells_bodyweight_summary
        ProgramId.BandsAndBells -> Res.string.program_bands_bells_summary
        ProgramId.BandBasics -> Res.string.program_band_basics_summary
        ProgramId.CoreOnTheMat -> Res.string.program_core_mat_summary
        ProgramId.OlympicFoundations -> Res.string.program_olympic_foundations_summary
        ProgramId.BarbellFiveByFive -> Res.string.program_five_by_five_summary
        ProgramId.DumbbellFullBody -> Res.string.program_dumbbell_full_body_summary
        ProgramId.DumbbellUpperLower -> Res.string.program_dumbbell_upper_lower_summary
        ProgramId.BarbellAndDumbbells -> Res.string.program_bar_and_dumbbells_summary
        ProgramId.FunctionalBasics -> Res.string.program_functional_basics_summary
        ProgramId.FunctionalAllRounder -> Res.string.program_functional_all_rounder_summary
    },
)

/**
 * A block's shape: "10 × 10", "5 × 1 a side", "3 × 0:30" for a hold, "10 every minute for 10 minutes",
 * "3 ladders of 1-2-3 a side", "5 ladders of 10-15-25-50", "3 × 11 (10–15)" building within a range; its own
 * rest, "75 s rest", when it keeps one; then the load it names, if it does: "5 × 10 · 24 kg", "3 × 15 · Medium",
 * unless not [withLoad]. [bands] are the user's, to name a band by.
 */
@Composable
fun blockLine(block: Block, bands: List<Band> = emptyList(), withLoad: Boolean = true): String {
    val count = blockCount(block)
    val rest = block.rest?.let { stringResource(Res.string.block_rest, it) }
    val line = rest?.let { stringResource(Res.string.common_joined, count, it) } ?: count
    val load = blockLoad(block, bands)?.takeIf { withLoad } ?: return line
    return stringResource(Res.string.common_joined, line, load)
}

/**
 * The load [block] names in words, "24 kg", "2 × 16 kg", a bar's "60 kg", "+10 kg" or a band's name; null for
 * none named.
 */
@Composable
fun blockLoad(block: Block, bands: List<Band> = emptyList()): String? = when (val load = block.load) {
    null, Load.Mat -> null

    is Load.Sized -> if (load.double) {
        pairWeightValue(load.kg, equipment = load.equipment)
    } else {
        weightValue(load.kg, load.equipment)
    }

    is Load.Bar -> weightValue(load.kg, Equipment.Barbell)

    is Load.Bodyweight -> if (load.kg > 0) {
        stringResource(Res.string.load_added, weightValue(load.kg, Equipment.Bodyweight))
    } else {
        stringResource(Res.string.log_added_none)
    }

    // By the user's own name for it now, where the caller has their bands.
    is Load.Banded -> load.band?.let { named -> bandName(bands.firstOrNull { it.id == named.id } ?: named) }
}

@Composable
private fun blockCount(block: Block): String {
    val count = blockShape(block)
    val range = block.ranged ?: return count
    return stringResource(Res.string.block_in_range, count, range.bottom, range.top)
}

@Composable
private fun blockShape(block: Block): String = when (block.kind) {
    BlockKind.Sets -> if (block.exercise.measure == Measure.Time) {
        stringResource(
            if (block.exercise.sided(block.double)) Res.string.block_hold_sided else Res.string.block_hold,
            block.rounds,
            formatClock(block.reps),
        )
    } else if (block.exercise.sided(block.double)) {
        stringResource(Res.string.block_sets_sided, block.rounds, block.reps)
    } else {
        stringResource(Res.string.block_sets, block.rounds, block.reps)
    }

    BlockKind.Emom -> pluralStringResource(Res.plurals.block_emom, block.rounds, block.rounds, block.reps)

    BlockKind.Ladder -> pluralStringResource(
        if (block.exercise.sided(block.double)) Res.plurals.block_ladder_sided else Res.plurals.block_ladder,
        block.rounds,
        block.rounds,
        block.rungs.joinToString("-"),
    )

    BlockKind.Density -> stringResource(Res.string.block_density, block.rounds, block.reps)
}
