// Keyframe tables: their shares of the rep and angles are data, as in every demo.
@file:Suppress("detekt.MagicNumber")

package dev.justinsmith.lift.ui.demo

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import dev.justinsmith.interval.ui.ExerciseRep
import dev.justinsmith.interval.ui.KettlebellReps
import dev.justinsmith.interval.ui.RepImplement
import dev.justinsmith.lift.ui.demo.BarbellPoses.atKnee
import dev.justinsmith.lift.ui.demo.BarbellPoses.bar
import dev.justinsmith.lift.ui.demo.BarbellPoses.extended
import dev.justinsmith.lift.ui.demo.BarbellPoses.floor
import dev.justinsmith.lift.ui.demo.BarbellPoses.overhead
import dev.justinsmith.lift.ui.demo.BarbellPoses.power
import dev.justinsmith.lift.ui.demo.BarbellPoses.pressRack
import dev.justinsmith.lift.ui.demo.BarbellPoses.pressing
import dev.justinsmith.lift.ui.demo.BarbellPoses.standing

// The dumbbell lifts. A dumbbell sits in the fist, so each rep says how it is seen (RepImplement): along its length
// where the handle runs front to back (a row, a carry, a split squat at the sides), end on where it runs across the
// body (a press, a curl, a deadlift), stood on end for the goblet squat. Where a bell lift moves the same way, its
// rep is the dumbbell's, with the dumbbell in the hand.

/** The goblet squat with one dumbbell stood on end at the chest: the bell's squat, cupped under the top head. */
val DumbbellGobletSquatDemo: ExerciseRep = KettlebellReps.GobletSquat.copy(implement = RepImplement.DumbbellUpright)

/** The overhead press: from the shoulder to a straight arm by the ear, the bell's press with the dumbbell end on. */
val DumbbellOverheadPressDemo: ExerciseRep = KettlebellReps.Press.copy(implement = RepImplement.DumbbellEndOn)

/** The row: hinged over a flat back, the free hand on a bench, the dumbbell pulled to the hip. */
val DumbbellRowDemo: ExerciseRep = RowDemo.copy(implement = RepImplement.Dumbbell)

/** The farmer's carry: a dumbbell hanging at each side, walking tall with short, steady steps. */
val DumbbellFarmersCarryDemo: ExerciseRep = FarmersWalkDemo.copy(implement = RepImplement.Dumbbell)

/** The Romanian deadlift: the dumbbells slid down the front of the legs as the hips go back, the back flat. */
val DumbbellRomanianDeadliftDemo: ExerciseRep = run {
    val bottom = bar(shin = 6f, thigh = -38f, torso = 78f, arm = -4f)
    dumbbellLift(
        seconds = 3.4f,
        still = 0.48f,
        phases = phases(0.1f to 0, 0.52f to 1, 1f to 2),
        implement = RepImplement.DumbbellEndOn,
        0f to standing,
        0.1f to standing,
        0.45f to bottom,
        0.52f to bottom,
        0.9f to standing,
        1f to standing,
    )
}

/** The split squat: a dumbbell at each side, the back knee dropped straight down, driven up through the front foot. */
val DumbbellSplitSquatDemo: ExerciseRep = run {
    fun stance(shin: Float, thigh: Float, farThigh: Float, farShin: Float) = Pose(
        shin = shin,
        thigh = thigh,
        torso = 0f,
        upperArm = 0f,
        forearm = 0f,
        farShin = farShin,
        farThigh = farThigh,
        farFoot = 75f,
    )
    val top = stance(shin = 6f, thigh = -45f, farThigh = 36.9f, farShin = 61.8f)
    val third = stance(shin = 7f, thigh = -53f, farThigh = 26.5f, farShin = 75.4f)
    val twoThirds = stance(shin = 8f, thigh = -62f, farThigh = 20.4f, farShin = 86.5f)
    val bottom = stance(shin = 10f, thigh = -80f, farThigh = 18.3f, farShin = 106.1f)
    dumbbellLift(
        seconds = 3f,
        still = 0.53f,
        phases = phases(0.1f to 0, 0.56f to 1, 1f to 2),
        implement = RepImplement.Dumbbell,
        0f to top,
        0.1f to top,
        0.24f to third,
        0.36f to twoThirds,
        0.5f to bottom,
        0.56f to bottom,
        0.72f to twoThirds,
        0.86f to third,
        1f to top,
    )
}

/** The step-up: a dumbbell at each side, one foot on the box, stood up through that leg and lowered slowly. */
val DumbbellStepUpDemo: ExerciseRep = run {
    val low = Pose(
        shin = 36.6f,
        thigh = -88.4f,
        torso = 6f,
        upperArm = 0f,
        forearm = 0f,
        farShin = 28.4f,
        farThigh = -10.6f,
    )
    val top = Pose(
        shin = 0f,
        thigh = 0f,
        torso = 0f,
        upperArm = 0f,
        forearm = 0f,
        farShin = -10f,
        farThigh = -70f,
        farFoot = 10f,
    )
    repOf(
        keyframes = listOf(
            Keyframe(at = 0f, pose = low),
            Keyframe(at = 0.1f, pose = low),
            Keyframe(at = 0.45f, pose = top),
            Keyframe(at = 0.55f, pose = top),
            Keyframe(at = 1f, pose = low),
        ),
        phases = phases(0.1f to 0, 0.55f to 1, 1f to 2),
        hold = Hold.Pair,
        secondsPerRep = 3f,
        still = 0.5f,
        anchor = Offset(Rig.ANKLE_X, Rig.FLOOR - BOX),
        props = listOf(bench(from = 175f, to = 290f, height = BOX)),
    ).copy(implement = RepImplement.Dumbbell)
}

/** The bench press: on a bench, the dumbbells lowered to the sides of the chest and pressed back up over it. */
val DumbbellBenchPressDemo: ExerciseRep = run {
    val lying = Pose(shin = -10f, thigh = -90f, torso = -90f, upperArm = 180f, forearm = 180f)
    val chest = lying.arms(upperArm = 64f, forearm = 180f)
    repOf(
        keyframes = pressed(lying, chest),
        phases = phases(0.12f to 0, 0.52f to 1, 1f to 2),
        hold = Hold.Pair,
        secondsPerRep = 2.8f,
        still = 0.12f,
        view = Rect(left = -60f, top = 60f, right = 300f, bottom = 380f),
        props = listOf(bench(from = -30f, to = 135f, height = 62f)),
    ).copy(implement = RepImplement.DumbbellEndOn)
}

/** The floor press: on the back with the knees bent, the dumbbells lowered until the upper arms rest on the floor. */
val DumbbellFloorPressDemo: ExerciseRep = run {
    val lying = Pose(shin = -35f, thigh = -134f, torso = -90f, upperArm = 180f, forearm = 180f)
    // The upper arms come down to the floor beside the ribs, the forearms upright over the elbows.
    val down = lying.arms(upperArm = 80f, forearm = 180f)
    repOf(
        keyframes = pressed(lying, down),
        phases = phases(0.12f to 0, 0.52f to 1, 1f to 2),
        hold = Hold.Pair,
        secondsPerRep = 2.8f,
        still = 0.12f,
        root = Root.Hips,
        view = Rect(left = -60f, top = 120f, right = 320f, bottom = 380f),
    ).copy(implement = RepImplement.DumbbellEndOn)
}

/** The curl: standing tall, the elbows pinned to the ribs, the dumbbells curled to the shoulders and lowered slowly. */
val DumbbellCurlDemo: ExerciseRep = run {
    val hanging = Pose(shin = 0f, thigh = 0f, torso = 0f, upperArm = 0f, forearm = 4f)
    val half = hanging.arms(upperArm = 2f, forearm = 80f)
    val curled = hanging.arms(upperArm = 6f, forearm = 150f)
    dumbbellLift(
        seconds = 2.8f,
        still = 0.44f,
        phases = phases(0.1f to 0, 0.48f to 1, 1f to 2),
        implement = RepImplement.DumbbellEndOn,
        0f to hanging,
        0.1f to hanging,
        0.26f to half,
        0.4f to curled,
        0.48f to curled,
        0.76f to half,
        1f to hanging,
    )
}

/**
 * The snatch: one dumbbell from between the feet, the hips driven and the dumbbell pulled up close, punched through
 * to a straight arm overhead above a quarter squat, stood up, then lowered to the shoulder and down.
 */
val DumbbellSnatchDemo: ExerciseRep = run {
    fun one(pose: Pose) = pose.stillHand()
    repOf(
        keyframes = listOf(
            Keyframe(at = 0f, pose = one(floor)),
            Keyframe(at = 0.08f, pose = one(floor)),
            Keyframe(at = 0.16f, pose = one(atKnee)),
            Keyframe(at = 0.26f, pose = one(extended)),
            Keyframe(at = 0.32f, pose = one(pressing over extended)),
            Keyframe(at = 0.38f, pose = one(overhead over power)),
            Keyframe(at = 0.44f, pose = one(overhead over power)),
            Keyframe(at = 0.56f, pose = one(overhead)),
            Keyframe(at = 0.64f, pose = one(overhead)),
            Keyframe(at = 0.74f, pose = one(pressRack)),
            Keyframe(at = 0.82f, pose = one(standing)),
            Keyframe(at = 0.92f, pose = one(atKnee)),
            Keyframe(at = 1f, pose = one(floor)),
        ),
        phases = listOf(
            DemoPhase(until = 0.08f, beat = DemoBeat.Set, cue = 0),
            DemoPhase(until = 0.32f, beat = DemoBeat.Drive, cue = 1),
            DemoPhase(until = 0.64f, beat = DemoBeat.Drive, cue = 2),
            DemoPhase(until = 1f, beat = DemoBeat.Ease, cue = 0),
        ),
        hold = Hold.NearHand,
        secondsPerRep = 3.4f,
        still = 0.6f,
    ).copy(implement = RepImplement.DumbbellEndOn)
}

/** This pose with both arms at [upperArm] and [forearm]: a dumbbell in each hand moves as the other does. */
private fun Pose.arms(upperArm: Float, forearm: Float) =
    copy(
        upperArm = upperArm,
        forearm = forearm,
        bell = forearm,
        farUpperArm = upperArm,
        farForearm = forearm,
        farBell = forearm,
    )

/** A press lying down: held at [top], lowered to [low] and pressed back, each at its share of the rep. */
private fun pressed(top: Pose, low: Pose) = listOf(
    Keyframe(at = 0f, pose = top),
    Keyframe(at = 0.12f, pose = top),
    Keyframe(at = 0.45f, pose = low),
    Keyframe(at = 0.52f, pose = low),
    Keyframe(at = 0.88f, pose = top),
    Keyframe(at = 1f, pose = top),
)

/** A lift with a dumbbell in each hand on the spot through these [poses], each at its share of the rep. */
private fun dumbbellLift(
    seconds: Float,
    still: Float,
    phases: List<DemoPhase>,
    implement: RepImplement,
    vararg poses: Pair<Float, Pose>,
) = repOf(
    keyframes = poses.map { (at, pose) -> Keyframe(at = at, pose = pose) },
    phases = phases,
    hold = Hold.Pair,
    secondsPerRep = seconds,
    still = still,
).copy(implement = implement)

/** How high the box of a step-up stands, in the rig's units. */
private const val BOX = 80f
