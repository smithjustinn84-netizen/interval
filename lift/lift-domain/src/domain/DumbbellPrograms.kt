package dev.justinsmith.lift.domain

/** Forty seconds of the farmer's carry, three times: the grip's work, last in a day. */
private val carries = Block(BuiltInExercise.DumbbellFarmersCarry, rounds = 3, reps = 40, double = true)

/** [rounds] sets of [exercise] building from [reps] to [top], and only then the next dumbbell up. */
private fun dumbbell(exercise: BuiltInExercise, rounds: Int, reps: Int, top: Int) =
    Block(exercise, rounds = rounds, reps = reps, double = exercise.doubles == Doubles.Always).upTo(top)

/** The press overhead with a dumbbell in each hand. */
private fun pressBoth(rounds: Int, reps: Int, top: Int) =
    Block(BuiltInExercise.DumbbellOverheadPress, rounds = rounds, reps = reps, double = true).upTo(top)

/** Five snatches a side: the day's one thrown lift, kept short. */
private fun snatches(rounds: Int) = Block(BuiltInExercise.DumbbellSnatch, rounds = rounds, reps = 5)

/**
 * The built-in programs done with dumbbells, and the one that sets them beside the bar. None names a load: the
 * first session starts at the dumbbell a lift starts at (or what was used last time). Dumbbells jump a long way
 * between sizes, so every counted block builds within a range of reps and only then takes the next size.
 */
internal val dumbbellPrograms: List<Program> = listOf(
    // Three days, every pattern each week, with nothing needed but the dumbbells: the press is from the floor.
    builtIn(
        ProgramId.DumbbellFullBody,
        days = listOf(
            listOf(
                dumbbell(BuiltInExercise.DumbbellGobletSquat, rounds = 3, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellFloorPress, rounds = 3, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellRow, rounds = 3, reps = 8, top = 12),
                carries,
            ),
            listOf(
                dumbbell(BuiltInExercise.DumbbellRomanianDeadlift, rounds = 3, reps = 8, top = 12),
                pressBoth(rounds = 3, reps = 6, top = 10),
                dumbbell(BuiltInExercise.DumbbellSplitSquat, rounds = 3, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellCurl, rounds = 2, reps = 10, top = 15),
            ),
            listOf(
                dumbbell(BuiltInExercise.DumbbellGobletSquat, rounds = 3, reps = 8, top = 12),
                pressBoth(rounds = 3, reps = 6, top = 10),
                dumbbell(BuiltInExercise.DumbbellRow, rounds = 3, reps = 8, top = 12),
                snatches(rounds = 3),
                dumbbell(BuiltInExercise.DumbbellLateralRaise, rounds = 2, reps = 10, top = 15),
            ),
        ),
        daysPerWeek = 3,
        weeks = 8,
    ),
    // Four days, upper and lower in turn, each twice a week: one heavier, one for reps. Wants a bench.
    builtIn(
        ProgramId.DumbbellUpperLower,
        days = listOf(
            listOf(
                dumbbell(BuiltInExercise.DumbbellBenchPress, rounds = 4, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellRow, rounds = 4, reps = 8, top = 12),
                pressBoth(rounds = 3, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellCurl, rounds = 3, reps = 10, top = 15),
            ),
            listOf(
                dumbbell(BuiltInExercise.DumbbellGobletSquat, rounds = 4, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellRomanianDeadlift, rounds = 4, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellStepUp, rounds = 3, reps = 8, top = 12),
                carries,
            ),
            listOf(
                pressBoth(rounds = 4, reps = 6, top = 10),
                dumbbell(BuiltInExercise.DumbbellBenchPress, rounds = 3, reps = 10, top = 15),
                dumbbell(BuiltInExercise.DumbbellRow, rounds = 3, reps = 10, top = 15),
                dumbbell(BuiltInExercise.DumbbellLateralRaise, rounds = 3, reps = 12, top = 15),
            ),
            listOf(
                dumbbell(BuiltInExercise.DumbbellSplitSquat, rounds = 4, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellRomanianDeadlift, rounds = 3, reps = 10, top = 15),
                dumbbell(BuiltInExercise.DumbbellGobletSquat, rounds = 3, reps = 10, top = 15),
                snatches(rounds = 4),
            ),
        ),
        daysPerWeek = 4,
        weeks = 8,
    ),
    // The bar for the day's heavy lift, a step heavier each time; dumbbells for what a bar does badly: a side at a
    // time, the small muscles, and the carry.
    builtIn(
        ProgramId.BarbellAndDumbbells,
        days = listOf(
            listOf(
                Block(BuiltInExercise.BarbellBackSquat, rounds = 3, reps = 5),
                Block(BuiltInExercise.BarbellBenchPress, rounds = 3, reps = 5),
                dumbbell(BuiltInExercise.DumbbellRow, rounds = 3, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellLateralRaise, rounds = 2, reps = 10, top = 15),
            ),
            listOf(
                Block(BuiltInExercise.BarbellDeadlift, rounds = 2, reps = 5),
                Block(BuiltInExercise.BarbellOverheadPress, rounds = 3, reps = 5),
                dumbbell(BuiltInExercise.DumbbellSplitSquat, rounds = 3, reps = 8, top = 12),
                dumbbell(BuiltInExercise.DumbbellCurl, rounds = 2, reps = 10, top = 15),
            ),
            listOf(
                Block(BuiltInExercise.BarbellFrontSquat, rounds = 3, reps = 5),
                dumbbell(BuiltInExercise.DumbbellBenchPress, rounds = 3, reps = 8, top = 12),
                Block(BuiltInExercise.BarbellRow, rounds = 3, reps = 8),
                dumbbell(BuiltInExercise.DumbbellRomanianDeadlift, rounds = 3, reps = 8, top = 12),
                carries,
            ),
        ),
        daysPerWeek = 3,
        weeks = 8,
    ),
)
