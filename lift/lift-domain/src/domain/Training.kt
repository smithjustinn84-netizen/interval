package dev.justinsmith.lift.domain

import kotlin.math.roundToLong

/**
 * An exercise Lift logs: one of the [BuiltInExercise]s, one the user added ([CustomExercise]), or one a set
 * names that this build can't ([UnknownExercise]). [perSide] ones are logged one side at a time, unless done
 * with two bells; [doubles] says whether they can be. Sets and programs store it by [key].
 */
sealed interface Exercise {
    /** How it is stored, with its sets and in programs; never changes once shipped. */
    val key: String

    /** What it is done with, which decides the load a set of it takes. */
    val equipment: Equipment

    /** Whether a set of it counts reps or time held. */
    val measure: Measure

    /** Where it works most. */
    val focus: Focus

    val perSide: Boolean

    val doubles: Doubles

    /** Whether a set of it is done with two bells, when [requested] is what was asked for. */
    fun doubled(requested: Boolean): Boolean = when (doubles) {
        Doubles.Never -> false
        Doubles.Optional -> requested
        Doubles.Always -> true
    }

    /** Whether a set of it, with two bells or not ([double]), is done one side at a time. */
    fun sided(double: Boolean): Boolean = perSide && !double

    companion object {
        /**
         * The exercise [key] names, as stored: a built-in, or one of [custom]; null for one this build doesn't
         * know (from a newer build) or that is gone.
         */
        fun parse(key: String, custom: List<CustomExercise> = emptyList()): Exercise? =
            if (key.startsWith(CUSTOM_EXERCISE_PREFIX)) {
                custom.firstOrNull { it.key == key }
            } else {
                BuiltInExercise.entries.firstOrNull { it.key == key }
            }

        /** The catalogue's order: the built-ins as they are declared, then the user's by name, then unknowns. */
        val order: Comparator<Exercise> = compareBy<Exercise> { exercise ->
            when (exercise) {
                is BuiltInExercise -> exercise.ordinal
                is CustomExercise -> BuiltInExercise.entries.size
                is UnknownExercise -> BuiltInExercise.entries.size + 1
            }
        }.thenBy { (it as? CustomExercise)?.name?.lowercase() }.thenBy { it.key }
    }
}

private const val CUSTOM_EXERCISE_PREFIX = "custom:"

/**
 * An exercise the user added, by its [uid], named as they wrote it, with [cues] to remember mid-set. An
 * [archived] one is out of the picker but keeps its sets. A kettlebell or dumbbell one can be done with two. It is
 * shown by the [figure] of a built-in done with the same equipment that moves as it does, or by none.
 */
data class CustomExercise(
    val uid: String,
    val name: String,
    override val equipment: Equipment,
    override val measure: Measure,
    override val perSide: Boolean,
    override val focus: Focus,
    val cues: String = "",
    val archived: Boolean = false,
    val figure: BuiltInExercise? = null,
) : Exercise {
    override val key: String get() = CUSTOM_EXERCISE_PREFIX + uid

    override val doubles: Doubles get() = if (equipment.sized) Doubles.Optional else Doubles.Never
}

/**
 * What a set names that this build can't: an exercise from a newer build, or one of the user's no longer
 * there. It keeps the set, with the [equipment] and [measure] the set was logged with, and whatever bells.
 */
data class UnknownExercise(
    override val key: String,
    override val equipment: Equipment,
    override val measure: Measure,
) : Exercise {
    override val focus: Focus get() = Focus.FullBody
    override val perSide: Boolean get() = false
    override val doubles: Doubles get() = Doubles.Optional
}

/** What makes a [CustomExercise], as the user lays it out. */
data class ExerciseDraft(
    val name: String = "",
    val equipment: Equipment = Equipment.Bodyweight,
    val measure: Measure = Measure.Reps,
    val perSide: Boolean = false,
    val focus: Focus = Focus.FullBody,
    val cues: String = "",
    val figure: BuiltInExercise? = null,
) {
    /** The built-ins it can be shown by: those done with its equipment. */
    val figures: List<BuiltInExercise> get() = BuiltInExercise.entries.filter { it.equipment == equipment }

    /** The draft done with [equipment] instead, which drops a figure done with another. */
    fun withEquipment(equipment: Equipment): ExerciseDraft =
        copy(equipment = equipment, figure = figure?.takeIf { it.equipment == equipment })
}

/**
 * The exercises that ship with the app, stored by name: a name, once shipped, never changes. Screens name
 * them from the app's strings. Only a kettlebell lift can be done with two bells, and a dumbbell lift with two
 * dumbbells: each dumbbell lift says whether it is.
 */
enum class BuiltInExercise(
    override val equipment: Equipment,
    override val perSide: Boolean,
    override val focus: Focus,
    override val measure: Measure = Measure.Reps,
    override val doubles: Doubles = if (equipment == Equipment.Kettlebell) Doubles.Optional else Doubles.Never,
) : Exercise {
    TwoHandSwing(Equipment.Kettlebell, perSide = false, Focus.FullBody, doubles = Doubles.Never),

    /** With two bells, the double swing. */
    OneHandSwing(Equipment.Kettlebell, perSide = true, Focus.FullBody),
    Clean(Equipment.Kettlebell, perSide = true, Focus.FullBody),
    Press(Equipment.Kettlebell, perSide = true, Focus.UpperBody),
    Snatch(Equipment.Kettlebell, perSide = true, Focus.FullBody),
    GetUp(Equipment.Kettlebell, perSide = true, Focus.FullBody, doubles = Doubles.Never),
    GobletSquat(Equipment.Kettlebell, perSide = false, Focus.LowerBody, doubles = Doubles.Never),
    Row(Equipment.Kettlebell, perSide = true, Focus.UpperBody),
    Jerk(Equipment.Kettlebell, perSide = true, Focus.FullBody),
    LongCycle(Equipment.Kettlebell, perSide = true, Focus.FullBody),
    Halo(Equipment.Kettlebell, perSide = false, Focus.UpperBody, doubles = Doubles.Never),
    FrontSquat(Equipment.Kettlebell, perSide = false, Focus.LowerBody),

    /** Dan John's Armor Building Complex with two bells: 2 cleans, a press and 3 front squats, as one rep. */
    ArmorBuildingComplex(Equipment.Kettlebell, perSide = false, Focus.FullBody, doubles = Doubles.Always),
    Deadlift(Equipment.Kettlebell, perSide = false, Focus.LowerBody),
    HighPull(Equipment.Kettlebell, perSide = true, Focus.FullBody),

    /** A reverse lunge with the bell in the rack, a side at a time; with two bells, both racked. */
    RackedLunge(Equipment.Kettlebell, perSide = true, Focus.LowerBody),

    /** Lunging forward a step at a time across the floor, the bell at your side; with two bells, one in each hand. */
    WalkingLunge(Equipment.Kettlebell, perSide = true, Focus.LowerBody),

    /** A push-up plank on two bells, rowing one up to the hip while the other holds you. */
    RenegadeRow(Equipment.Kettlebell, perSide = true, Focus.UpperBody, doubles = Doubles.Always),

    /**
     * On the back, one bell held up over the chest in both hands, a leg reaching out at a time; the bodyweight
     * dead bug is [DeadBug].
     */
    KettlebellDeadBug(Equipment.Kettlebell, perSide = true, Focus.Core, doubles = Doubles.Never),
    Windmill(Equipment.Kettlebell, perSide = true, Focus.Core, doubles = Doubles.Never),
    BottomsUpPress(Equipment.Kettlebell, perSide = true, Focus.UpperBody, doubles = Doubles.Never),

    /** Iron Cardio: a clean, a press and a squat, as one rep; with two bells, double Iron Cardio. */
    IronCardio(Equipment.Kettlebell, perSide = true, Focus.FullBody),

    /** A clean to the rack and a press overhead, as one rep; with two bells, the double clean and press. */
    CleanAndPress(Equipment.Kettlebell, perSide = true, Focus.FullBody),

    /** A front squat driven straight into a press overhead; with one bell, held by the horns at the chest. */
    Thruster(Equipment.Kettlebell, perSide = false, Focus.FullBody),

    /**
     * A snatch lowered to the rack before the next swing, to spare the hands; with two bells, the double half snatch.
     */
    HalfSnatch(Equipment.Kettlebell, perSide = true, Focus.FullBody),

    /** A press driven off a short dip of the knees, locked out standing tall; with two bells, both racked. */
    PushPress(Equipment.Kettlebell, perSide = true, Focus.UpperBody),

    /** Walking tall with a heavy bell in each hand at your sides. */
    FarmersWalk(Equipment.Kettlebell, perSide = false, Focus.FullBody, Measure.Time, Doubles.Always),

    /** Walking tall with one bell at your side, staying level against the pull. */
    SuitcaseCarry(Equipment.Kettlebell, perSide = true, Focus.Core, Measure.Time, Doubles.Never),

    /** Walking with the bell in the rack, elbow tucked; with two bells, both racked. */
    RackCarry(Equipment.Kettlebell, perSide = true, Focus.Core, Measure.Time),

    /** Walking with the bell held upside down at shoulder height, crushing the handle. */
    BottomsUpCarry(Equipment.Kettlebell, perSide = true, Focus.Core, Measure.Time, Doubles.Never),

    // Barbell: the Olympic lifts and their pulls and squats, then the strength lifts. Prefixed, so a key never
    // clashes with a bell lift's.
    BarbellSnatch(Equipment.Barbell, perSide = false, Focus.FullBody),

    /** A clean and a jerk, as one rep. */
    BarbellCleanAndJerk(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellClean(Equipment.Barbell, perSide = false, Focus.FullBody),

    /** The split jerk, from the rack. */
    BarbellJerk(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellPowerSnatch(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellPowerClean(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellHangSnatch(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellHangClean(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellSnatchPull(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellCleanPull(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellOverheadSquat(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellSnatchBalance(Equipment.Barbell, perSide = false, Focus.FullBody),
    BarbellPushPress(Equipment.Barbell, perSide = false, Focus.UpperBody),
    BarbellBackSquat(Equipment.Barbell, perSide = false, Focus.LowerBody),
    BarbellFrontSquat(Equipment.Barbell, perSide = false, Focus.LowerBody),
    BarbellDeadlift(Equipment.Barbell, perSide = false, Focus.LowerBody),
    BarbellRomanianDeadlift(Equipment.Barbell, perSide = false, Focus.LowerBody),
    BarbellBenchPress(Equipment.Barbell, perSide = false, Focus.UpperBody),
    BarbellOverheadPress(Equipment.Barbell, perSide = false, Focus.UpperBody),
    BarbellRow(Equipment.Barbell, perSide = false, Focus.UpperBody),

    // Dumbbells: the essentials, each saying whether it takes one dumbbell or two. Prefixed, so a key never
    // clashes with a bell lift's or the bar's.

    /** One dumbbell held on end at the chest in both hands. */
    DumbbellGobletSquat(Equipment.Dumbbell, perSide = false, Focus.LowerBody, doubles = Doubles.Never),

    /** A dumbbell at each side, one leg back: a side at a time, both dumbbells held throughout ([sided]). */
    DumbbellSplitSquat(Equipment.Dumbbell, perSide = true, Focus.LowerBody, doubles = Doubles.Always),

    /** A dumbbell at each side, stepping up onto a box or bench, a side at a time. */
    DumbbellStepUp(Equipment.Dumbbell, perSide = true, Focus.LowerBody, doubles = Doubles.Always),
    DumbbellRomanianDeadlift(Equipment.Dumbbell, perSide = false, Focus.LowerBody, doubles = Doubles.Always),

    /** On a bench, a dumbbell in each hand. */
    DumbbellBenchPress(Equipment.Dumbbell, perSide = false, Focus.UpperBody, doubles = Doubles.Always),

    /** The bench press from the floor, the upper arms stopping on it: no bench needed. */
    DumbbellFloorPress(Equipment.Dumbbell, perSide = false, Focus.UpperBody, doubles = Doubles.Always),

    /** Pressed overhead standing: one dumbbell a side at a time, or both together. */
    DumbbellOverheadPress(Equipment.Dumbbell, perSide = true, Focus.UpperBody, doubles = Doubles.Optional),

    /** One dumbbell rowed to the hip, the other hand on a bench or a knee. */
    DumbbellRow(Equipment.Dumbbell, perSide = true, Focus.UpperBody, doubles = Doubles.Never),
    DumbbellCurl(Equipment.Dumbbell, perSide = false, Focus.UpperBody, doubles = Doubles.Always),
    DumbbellLateralRaise(Equipment.Dumbbell, perSide = false, Focus.UpperBody, doubles = Doubles.Always),

    /** One dumbbell from between the feet to overhead in one pull. */
    DumbbellSnatch(Equipment.Dumbbell, perSide = true, Focus.FullBody, doubles = Doubles.Never),

    /** Walking tall with a heavy dumbbell in each hand at your sides. */
    DumbbellFarmersCarry(Equipment.Dumbbell, perSide = false, Focus.FullBody, Measure.Time, Doubles.Always),

    PushUp(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    InclinePushUp(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    PikePushUp(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    BenchDip(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    PullUp(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    ChinUp(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    InvertedRow(Equipment.Bodyweight, perSide = false, Focus.UpperBody),
    AirSquat(Equipment.Bodyweight, perSide = false, Focus.LowerBody),
    SplitSquat(Equipment.Bodyweight, perSide = true, Focus.LowerBody),
    ReverseLunge(Equipment.Bodyweight, perSide = true, Focus.LowerBody),
    BulgarianSplitSquat(Equipment.Bodyweight, perSide = true, Focus.LowerBody),
    StepUp(Equipment.Bodyweight, perSide = true, Focus.LowerBody),
    GluteBridge(Equipment.Bodyweight, perSide = false, Focus.LowerBody),
    SingleLegGluteBridge(Equipment.Bodyweight, perSide = true, Focus.LowerBody),
    WallSit(Equipment.Bodyweight, perSide = false, Focus.LowerBody, Measure.Time),
    CalfRaise(Equipment.Bodyweight, perSide = false, Focus.LowerBody),
    Plank(Equipment.Bodyweight, perSide = false, Focus.Core, Measure.Time),
    SidePlank(Equipment.Bodyweight, perSide = true, Focus.Core, Measure.Time),
    HollowHold(Equipment.Bodyweight, perSide = false, Focus.Core, Measure.Time),
    DeadBug(Equipment.Bodyweight, perSide = true, Focus.Core),
    Burpee(Equipment.Bodyweight, perSide = false, Focus.FullBody),
    MountainClimber(Equipment.Bodyweight, perSide = false, Focus.FullBody),

    // Bands: pulls assume a door anchor or a post. Prefixed, so a key never clashes with a bell lift's.
    BandPullApart(Equipment.Band, perSide = false, Focus.UpperBody),
    BandFacePull(Equipment.Band, perSide = false, Focus.UpperBody),
    BandSeatedRow(Equipment.Band, perSide = false, Focus.UpperBody),
    BandLatPulldown(Equipment.Band, perSide = false, Focus.UpperBody),
    BandChestPress(Equipment.Band, perSide = false, Focus.UpperBody),
    BandOverheadPress(Equipment.Band, perSide = false, Focus.UpperBody),
    BandBicepsCurl(Equipment.Band, perSide = false, Focus.UpperBody),
    BandTricepsPushdown(Equipment.Band, perSide = false, Focus.UpperBody),
    BandPallofPress(Equipment.Band, perSide = true, Focus.Core),
    BandWoodchop(Equipment.Band, perSide = true, Focus.Core),
    BandSquat(Equipment.Band, perSide = false, Focus.LowerBody),
    BandGoodMorning(Equipment.Band, perSide = false, Focus.LowerBody),
    BandGluteBridge(Equipment.Band, perSide = false, Focus.LowerBody),
    BandLateralWalk(Equipment.Band, perSide = true, Focus.LowerBody),
    BandClamshell(Equipment.Band, perSide = true, Focus.LowerBody),

    // Mat Pilates, in the classical order.
    Hundred(Equipment.Mat, perSide = false, Focus.Core),
    RollUp(Equipment.Mat, perSide = false, Focus.Core),
    SingleLegCircles(Equipment.Mat, perSide = true, Focus.Core),
    RollingLikeABall(Equipment.Mat, perSide = false, Focus.Core),
    SingleLegStretch(Equipment.Mat, perSide = false, Focus.Core),
    DoubleLegStretch(Equipment.Mat, perSide = false, Focus.Core),
    Scissors(Equipment.Mat, perSide = false, Focus.Core),
    CrissCross(Equipment.Mat, perSide = false, Focus.Core),
    SpineStretchForward(Equipment.Mat, perSide = false, Focus.FullBody),
    Saw(Equipment.Mat, perSide = true, Focus.FullBody),
    Swan(Equipment.Mat, perSide = false, Focus.UpperBody),
    SingleLegKick(Equipment.Mat, perSide = true, Focus.LowerBody),
    SideKickSeries(Equipment.Mat, perSide = true, Focus.LowerBody),
    Teaser(Equipment.Mat, perSide = false, Focus.Core),
    Swimming(Equipment.Mat, perSide = false, Focus.FullBody, Measure.Time),
    ShoulderBridge(Equipment.Mat, perSide = true, Focus.LowerBody),
    Seal(Equipment.Mat, perSide = false, Focus.Core),
    LegPullFront(Equipment.Mat, perSide = false, Focus.FullBody),

    // The stretches of the shipped mobility flows, held for a time: the hips and shoulders, the wrists and
    // fingers, the spine and hamstrings. Each sided one is done a side at a time.
    HipSwitch(Equipment.Mat, perSide = false, Focus.LowerBody, Measure.Time),
    HipFlexorLunge(Equipment.Mat, perSide = true, Focus.LowerBody, Measure.Time),
    DeepSquat(Equipment.Mat, perSide = false, Focus.LowerBody, Measure.Time),
    WorldsGreatestStretch(Equipment.Mat, perSide = true, Focus.FullBody, Measure.Time),
    ThreadTheNeedle(Equipment.Mat, perSide = true, Focus.UpperBody, Measure.Time),
    ShoulderCircles(Equipment.Mat, perSide = true, Focus.UpperBody, Measure.Time),
    WristCircles(Equipment.Mat, perSide = false, Focus.UpperBody, Measure.Time),
    PalmsDownFingersBack(Equipment.Mat, perSide = false, Focus.UpperBody, Measure.Time),
    BacksOfTheHands(Equipment.Mat, perSide = false, Focus.UpperBody, Measure.Time),
    FingerPulls(Equipment.Mat, perSide = true, Focus.UpperBody, Measure.Time),
    ForearmStretch(Equipment.Mat, perSide = true, Focus.UpperBody, Measure.Time),
    CatCow(Equipment.Mat, perSide = false, Focus.Core, Measure.Time),
    ChildsPose(Equipment.Mat, perSide = false, Focus.FullBody, Measure.Time),
    Cobra(Equipment.Mat, perSide = false, Focus.Core, Measure.Time),
    DownwardDog(Equipment.Mat, perSide = false, Focus.FullBody, Measure.Time),
    HalfSplit(Equipment.Mat, perSide = true, Focus.LowerBody, Measure.Time),
    ForwardFold(Equipment.Mat, perSide = false, Focus.LowerBody, Measure.Time),
    Pigeon(Equipment.Mat, perSide = true, Focus.LowerBody, Measure.Time),
    LyingTwist(Equipment.Mat, perSide = true, Focus.Core, Measure.Time),

    // The floor drills: Mark Wildman's four foundations of the core (the spinal rock, which builds to the same-side
    // shoulder roll, the sit-up and the V-up across; the cross touch is the criss-cross), what a grappler drills
    // before rolling, and the two hip openers after it, held for a time.
    SpinalRock(Equipment.Mat, perSide = false, Focus.Core),
    ShoulderRoll(Equipment.Mat, perSide = true, Focus.Core),
    SitUp(Equipment.Mat, perSide = false, Focus.Core),
    CrossVUp(Equipment.Mat, perSide = false, Focus.Core),
    HipEscape(Equipment.Mat, perSide = true, Focus.Core),
    BridgeAndRoll(Equipment.Mat, perSide = true, Focus.FullBody),
    TechnicalStandUp(Equipment.Mat, perSide = true, Focus.FullBody),
    SitOut(Equipment.Mat, perSide = false, Focus.FullBody),
    Butterfly(Equipment.Mat, perSide = false, Focus.LowerBody, Measure.Time),
    FrogStretch(Equipment.Mat, perSide = false, Focus.LowerBody, Measure.Time),
    ;

    override val key: String get() = name

    /** A split stance works one leg at a time whatever is held: two dumbbells never make it both sides at once. */
    override fun sided(double: Boolean): Boolean =
        perSide && (!double || this == DumbbellSplitSquat || this == DumbbellStepUp)
}

/** The built-in kettlebell lifts, in order. */
val kettlebellLifts: List<BuiltInExercise> = BuiltInExercise.entries.filter { it.equipment == Equipment.Kettlebell }

/** The built-in barbell lifts, in order. */
val barbellLifts: List<BuiltInExercise> = BuiltInExercise.entries.filter { it.equipment == Equipment.Barbell }

/** The built-in dumbbell lifts, in order. */
val dumbbellLifts: List<BuiltInExercise> = BuiltInExercise.entries.filter { it.equipment == Equipment.Dumbbell }

/** What an exercise is done with. */
enum class Equipment { Kettlebell, Barbell, Dumbbell, Bodyweight, Band, Mat }

/** Whether it comes in fixed sizes held one or two at a time: a kettlebell or a dumbbell ([Load.Sized]). */
val Equipment.sized: Boolean get() = this == Equipment.Kettlebell || this == Equipment.Dumbbell

/** How a set is counted: reps, or the time held. */
enum class Measure { Reps, Time }

/** Where an exercise works most. */
enum class Focus { UpperBody, LowerBody, Core, FullBody }

/** Whether a lift can be done with a bell in each hand: never, by choice, or only so. */
enum class Doubles { Never, Optional, Always }

/** The side a one-sided set was done on. */
enum class Side { Left, Right }

/** The side a one-sided exercise goes on with. */
val Side.other: Side get() = if (this == Side.Left) Side.Right else Side.Left

/** The resistance bands every user starts with, lightest first, as the common colours run; see [Band]. */
enum class BandLevel { ExtraLight, Light, Medium, Heavy, ExtraHeavy }

/**
 * One logged set: [reps] of [exercise] with its [load], on [side] for a one-sided lift. The set keeps the load
 * it was done with, equipment and all, so changing an exercise later never changes what its sets were. A held
 * set lasted [seconds].
 */
data class SetLog(
    val id: Long,
    val exercise: Exercise,
    val load: Load,
    val reps: Int,
    val side: Side?,
    val loggedAtEpochMillis: Long,
    val seconds: Int? = null,
    /**
     * A warm-up, logged before the work: kept and shown with the session's sets, but left out of everything a
     * working set counts toward (see [working]).
     */
    val warmUp: Boolean = false,
) {
    /** Whether it was done with two bells, or two dumbbells. */
    val double: Boolean get() = load.double

    /** The weight moved: what one rep of its [load] moves, times the reps. */
    val tonnageKg: Double get() = load.movedKg * reps

    companion object {
        /**
         * A set as its parts are stored: its [kg], two bells or not ([double]) and [band], read as a load of
         * [equipment] (what [exercise] is done with, unless the set kept another).
         */
        @Suppress("detekt.LongParameterList") // A stored set's columns.
        fun of(
            id: Long,
            exercise: Exercise,
            kg: Double,
            reps: Int,
            side: Side?,
            loggedAtEpochMillis: Long,
            double: Boolean = false,
            equipment: Equipment = exercise.equipment,
            seconds: Int? = null,
            band: Band? = null,
            warmUp: Boolean = false,
        ): SetLog =
            SetLog(id, exercise, Load.of(equipment, kg, double, band), reps, side, loggedAtEpochMillis, seconds, warmUp)
    }
}

/**
 * A session of sets. While [finishedAtEpochMillis] is null it is the one in progress. [title] is set when
 * it finishes, in the words the screen chose.
 */
data class LiftSession(
    val uid: String,
    val startedAtEpochMillis: Long,
    val finishedAtEpochMillis: Long?,
    val title: String,
    val sets: List<SetLog>,
    /** The program it is a day of, or null for a free session. */
    val program: ProgramKey? = null,
    /** The day's plan as this session changed it; null while it is as programmed. */
    val plan: SessionPlan? = null,
    /** Which day of [program] it was, from 1; null for a free session, or one logged before sessions kept it. */
    val day: Int? = null,
    /** How hard it felt and a note on it, as said on its summary; null until said. */
    val effort: PerceivedEffort? = null,
    val note: String? = null,
    /** The timer running in it, kept so a process killed in it goes on with it; null with none, and once finished. */
    val timer: SavedTimer? = null,
    /** Its heart rate, average and peak in beats a minute, as a watch recorded it in health; null until read. */
    val averageBpm: Int? = null,
    val peakBpm: Int? = null,
    /** 5-second BPM samples recorded live by the paired heart-rate sensor; null when none were recorded. */
    val heartRateSamples: List<Int>? = null,
) {
    /** The sets that count: every one logged but the warm-ups. */
    val workingSets: List<SetLog> get() = sets.working()

    /** The weight moved and the reps, in the working sets: a warm-up adds to neither. */
    val tonnageKg: Double get() = workingSets.sumOf { it.tonnageKg }

    val reps: Int get() = workingSets.sumOf { it.reps }

    /** The lifts done, in the order first done. */
    val exercises: List<Exercise> get() = sets.map { it.exercise }.distinct()

    /** How long it ran, up to [nowMillis] while in progress. */
    fun elapsedSeconds(nowMillis: Long): Int =
        (((finishedAtEpochMillis ?: nowMillis) - startedAtEpochMillis) / MILLIS_PER_SECOND).toInt().coerceAtLeast(0)

    private companion object {
        const val MILLIS_PER_SECOND = 1000L
    }
}

/**
 * These sets without the warm-ups: what records, progression, a planned set ticked off, pace, density, the
 * challenges and tests, a suggested load and a session's totals go by. Everything that is about the body
 * rather than the work (the grip's load, the muscles worked, a first set at a new bell, time spent) and
 * everything shown, changed or put back takes every set.
 */
fun List<SetLog>.working(): List<SetLog> = if (none { it.warmUp }) this else filterNot { it.warmUp }

/**
 * Every set of these sessions, held newest first as the repository holds them, oldest first: the order a
 * suggestion reads the last one done from.
 */
fun List<LiftSession>.setsOldestFirst(): List<SetLog> = asReversed().flatMap { it.sets }

/** The bell sizes Lift offers, in kilograms: the common competition and cast-iron steps. */
val standardBells: List<Double> = listOf(
    4.0, 6.0, 8.0, 10.0, 12.0, 14.0, 16.0, 18.0, 20.0, 22.0,
    24.0, 26.0, 28.0, 30.0, 32.0, 36.0, 40.0, 44.0, 48.0,
)

/**
 * A weight as Lift writes it, to the hundredth and no further than it needs: "24", "1.5", or a change plate's
 * "1.25".
 */
fun formatKg(kg: Double): String {
    val hundredths = (kg * HUNDREDTHS).roundToLong()
    val whole = hundredths / HUNDREDTHS
    val part = hundredths % HUNDREDTHS
    return when {
        part == 0L -> whole.toString()
        part % TENTH == 0L -> "$whole.${part / TENTH}"
        else -> "$whole.${part.toString().padStart(2, '0')}"
    }
}

private const val HUNDREDTHS = 100L
private const val TENTH = 10L
