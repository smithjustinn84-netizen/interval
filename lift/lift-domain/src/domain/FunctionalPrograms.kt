package dev.justinsmith.lift.domain

/**
 * [rounds] sets of [exercise] building from [reps] to [top], one of a couplet: two of these side by side are done in
 * turn, resting after both.
 */
private fun paired(exercise: Exercise, rounds: Int, reps: Int, top: Int) =
    Block(exercise, rounds = rounds, reps = reps, superset = SupersetRest.Shared).upTo(top)

/** As many rounds of [reps] [exercise] as fit [minutes]: the day's short, hard finish. */
private fun finisher(exercise: Exercise, minutes: Int, reps: Int) =
    Block(exercise, rounds = minutes, reps = reps, kind = BlockKind.Density)

/** [reps] of [exercise] at the top of each minute for [minutes]: a one-sided lift changes hands each minute. */
private fun everyMinute(exercise: Exercise, minutes: Int, reps: Int) =
    Block(exercise, rounds = minutes, reps = reps, kind = BlockKind.Emom)

/**
 * The functional fitness programs, after CrossFit's way: a day of a strength lift, then two lifts done back to back
 * (a superset, rested after both), then a short finish against the clock, a density block or an EMOM. None names a
 * load. The basics need one bell and the floor; the all-rounder the bar too, a pull-up bar and a box to step onto.
 */
internal val functionalPrograms: List<Program> = listOf(
    // Squat, hinge, press and pull with one bell, push-ups and burpees: the movements first, the clock after.
    builtIn(
        ProgramId.FunctionalBasics,
        days = listOf(
            listOf(
                Block(BuiltInExercise.GobletSquat, rounds = 4, reps = 6).upTo(10),
                paired(BuiltInExercise.PushUp, rounds = 3, reps = 6, top = 12),
                paired(BuiltInExercise.Row, rounds = 3, reps = 8, top = 12),
                finisher(BuiltInExercise.Burpee, minutes = 6, reps = 5),
            ),
            listOf(
                Block(BuiltInExercise.TwoHandSwing, rounds = 5, reps = 10).upTo(15),
                paired(BuiltInExercise.Press, rounds = 3, reps = 5, top = 8),
                paired(BuiltInExercise.SitUp, rounds = 3, reps = 10, top = 15),
                finisher(BuiltInExercise.Thruster, minutes = 6, reps = 5),
            ),
            listOf(
                Block(BuiltInExercise.Deadlift, rounds = 3, reps = 8).upTo(12),
                paired(BuiltInExercise.ReverseLunge, rounds = 3, reps = 6, top = 10),
                paired(BuiltInExercise.PushUp, rounds = 3, reps = 8, top = 15),
                everyMinute(BuiltInExercise.TwoHandSwing, minutes = 10, reps = 10),
            ),
        ),
        daysPerWeek = 3,
        weeks = 8,
    ),
    // Four days: the squat, the clean, the deadlift and the front squat under the bar, the pull-up and the box beside
    // them, and a different finish each day.
    builtIn(
        ProgramId.FunctionalAllRounder,
        days = listOf(
            listOf(
                Block(BuiltInExercise.BarbellBackSquat, rounds = 5, reps = 5),
                paired(BuiltInExercise.PullUp, rounds = 4, reps = 5, top = 8),
                paired(BuiltInExercise.PushUp, rounds = 4, reps = 10, top = 15),
                finisher(BuiltInExercise.Burpee, minutes = 7, reps = 5),
            ),
            listOf(
                Block(BuiltInExercise.BarbellPowerClean, rounds = 5, reps = 3),
                Block(BuiltInExercise.BarbellPushPress, rounds = 3, reps = 5),
                paired(BuiltInExercise.ReverseLunge, rounds = 3, reps = 6, top = 10),
                paired(BuiltInExercise.Row, rounds = 3, reps = 8, top = 12),
                finisher(BuiltInExercise.TwoHandSwing, minutes = 8, reps = 10),
            ),
            listOf(
                Block(BuiltInExercise.BarbellDeadlift, rounds = 3, reps = 5),
                paired(BuiltInExercise.StepUp, rounds = 3, reps = 8, top = 12),
                paired(BuiltInExercise.SitUp, rounds = 3, reps = 10, top = 15),
                everyMinute(BuiltInExercise.Thruster, minutes = 10, reps = 5),
            ),
            listOf(
                Block(BuiltInExercise.BarbellFrontSquat, rounds = 3, reps = 5),
                paired(BuiltInExercise.ChinUp, rounds = 3, reps = 5, top = 8),
                paired(BuiltInExercise.Press, rounds = 3, reps = 5, top = 8),
                everyMinute(BuiltInExercise.Snatch, minutes = 10, reps = 5),
            ),
        ),
        daysPerWeek = 4,
        weeks = 8,
    ),
)
