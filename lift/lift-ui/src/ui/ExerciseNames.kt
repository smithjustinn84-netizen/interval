package dev.justinsmith.lift.ui

import dev.justinsmith.lift.domain.BuiltInExercise
import dev.justinsmith.lift.ui.resources.Res
import dev.justinsmith.lift.ui.resources.exercise_air_squat
import dev.justinsmith.lift.ui.resources.exercise_armor_building_complex
import dev.justinsmith.lift.ui.resources.exercise_backs_of_the_hands
import dev.justinsmith.lift.ui.resources.exercise_band_biceps_curl
import dev.justinsmith.lift.ui.resources.exercise_band_chest_press
import dev.justinsmith.lift.ui.resources.exercise_band_clamshell
import dev.justinsmith.lift.ui.resources.exercise_band_face_pull
import dev.justinsmith.lift.ui.resources.exercise_band_glute_bridge
import dev.justinsmith.lift.ui.resources.exercise_band_good_morning
import dev.justinsmith.lift.ui.resources.exercise_band_lat_pulldown
import dev.justinsmith.lift.ui.resources.exercise_band_lateral_walk
import dev.justinsmith.lift.ui.resources.exercise_band_overhead_press
import dev.justinsmith.lift.ui.resources.exercise_band_pallof_press
import dev.justinsmith.lift.ui.resources.exercise_band_pull_apart
import dev.justinsmith.lift.ui.resources.exercise_band_seated_row
import dev.justinsmith.lift.ui.resources.exercise_band_squat
import dev.justinsmith.lift.ui.resources.exercise_band_triceps_pushdown
import dev.justinsmith.lift.ui.resources.exercise_band_woodchop
import dev.justinsmith.lift.ui.resources.exercise_barbell_back_squat
import dev.justinsmith.lift.ui.resources.exercise_barbell_bench_press
import dev.justinsmith.lift.ui.resources.exercise_barbell_clean
import dev.justinsmith.lift.ui.resources.exercise_barbell_clean_and_jerk
import dev.justinsmith.lift.ui.resources.exercise_barbell_clean_pull
import dev.justinsmith.lift.ui.resources.exercise_barbell_deadlift
import dev.justinsmith.lift.ui.resources.exercise_barbell_front_squat
import dev.justinsmith.lift.ui.resources.exercise_barbell_hang_clean
import dev.justinsmith.lift.ui.resources.exercise_barbell_hang_snatch
import dev.justinsmith.lift.ui.resources.exercise_barbell_jerk
import dev.justinsmith.lift.ui.resources.exercise_barbell_overhead_press
import dev.justinsmith.lift.ui.resources.exercise_barbell_overhead_squat
import dev.justinsmith.lift.ui.resources.exercise_barbell_power_clean
import dev.justinsmith.lift.ui.resources.exercise_barbell_power_snatch
import dev.justinsmith.lift.ui.resources.exercise_barbell_push_press
import dev.justinsmith.lift.ui.resources.exercise_barbell_romanian_deadlift
import dev.justinsmith.lift.ui.resources.exercise_barbell_row
import dev.justinsmith.lift.ui.resources.exercise_barbell_snatch
import dev.justinsmith.lift.ui.resources.exercise_barbell_snatch_balance
import dev.justinsmith.lift.ui.resources.exercise_barbell_snatch_pull
import dev.justinsmith.lift.ui.resources.exercise_bench_dip
import dev.justinsmith.lift.ui.resources.exercise_bottoms_up_carry
import dev.justinsmith.lift.ui.resources.exercise_bottoms_up_press
import dev.justinsmith.lift.ui.resources.exercise_bridge_and_roll
import dev.justinsmith.lift.ui.resources.exercise_bulgarian_split_squat
import dev.justinsmith.lift.ui.resources.exercise_burpee
import dev.justinsmith.lift.ui.resources.exercise_butterfly
import dev.justinsmith.lift.ui.resources.exercise_calf_raise
import dev.justinsmith.lift.ui.resources.exercise_cat_cow
import dev.justinsmith.lift.ui.resources.exercise_childs_pose
import dev.justinsmith.lift.ui.resources.exercise_chin_up
import dev.justinsmith.lift.ui.resources.exercise_clean
import dev.justinsmith.lift.ui.resources.exercise_clean_and_press
import dev.justinsmith.lift.ui.resources.exercise_cobra
import dev.justinsmith.lift.ui.resources.exercise_criss_cross
import dev.justinsmith.lift.ui.resources.exercise_cross_v_up
import dev.justinsmith.lift.ui.resources.exercise_dead_bug
import dev.justinsmith.lift.ui.resources.exercise_deadlift
import dev.justinsmith.lift.ui.resources.exercise_deep_squat
import dev.justinsmith.lift.ui.resources.exercise_double_leg_stretch
import dev.justinsmith.lift.ui.resources.exercise_downward_dog
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_bench_press
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_curl
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_farmers_carry
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_floor_press
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_goblet_squat
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_lateral_raise
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_overhead_press
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_romanian_deadlift
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_row
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_snatch
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_split_squat
import dev.justinsmith.lift.ui.resources.exercise_dumbbell_step_up
import dev.justinsmith.lift.ui.resources.exercise_farmers_walk
import dev.justinsmith.lift.ui.resources.exercise_finger_pulls
import dev.justinsmith.lift.ui.resources.exercise_forearm_stretch
import dev.justinsmith.lift.ui.resources.exercise_forward_fold
import dev.justinsmith.lift.ui.resources.exercise_frog_stretch
import dev.justinsmith.lift.ui.resources.exercise_front_squat
import dev.justinsmith.lift.ui.resources.exercise_get_up
import dev.justinsmith.lift.ui.resources.exercise_glute_bridge
import dev.justinsmith.lift.ui.resources.exercise_goblet_squat
import dev.justinsmith.lift.ui.resources.exercise_half_snatch
import dev.justinsmith.lift.ui.resources.exercise_half_split
import dev.justinsmith.lift.ui.resources.exercise_halo
import dev.justinsmith.lift.ui.resources.exercise_high_pull
import dev.justinsmith.lift.ui.resources.exercise_hip_escape
import dev.justinsmith.lift.ui.resources.exercise_hip_flexor_lunge
import dev.justinsmith.lift.ui.resources.exercise_hip_switch
import dev.justinsmith.lift.ui.resources.exercise_hollow_hold
import dev.justinsmith.lift.ui.resources.exercise_hundred
import dev.justinsmith.lift.ui.resources.exercise_incline_push_up
import dev.justinsmith.lift.ui.resources.exercise_inverted_row
import dev.justinsmith.lift.ui.resources.exercise_iron_cardio
import dev.justinsmith.lift.ui.resources.exercise_jerk
import dev.justinsmith.lift.ui.resources.exercise_kettlebell_dead_bug
import dev.justinsmith.lift.ui.resources.exercise_leg_pull_front
import dev.justinsmith.lift.ui.resources.exercise_long_cycle
import dev.justinsmith.lift.ui.resources.exercise_lying_twist
import dev.justinsmith.lift.ui.resources.exercise_mountain_climber
import dev.justinsmith.lift.ui.resources.exercise_one_hand_swing
import dev.justinsmith.lift.ui.resources.exercise_palms_down_fingers_back
import dev.justinsmith.lift.ui.resources.exercise_pigeon
import dev.justinsmith.lift.ui.resources.exercise_pike_push_up
import dev.justinsmith.lift.ui.resources.exercise_plank
import dev.justinsmith.lift.ui.resources.exercise_press
import dev.justinsmith.lift.ui.resources.exercise_pull_up
import dev.justinsmith.lift.ui.resources.exercise_push_press
import dev.justinsmith.lift.ui.resources.exercise_push_up
import dev.justinsmith.lift.ui.resources.exercise_rack_carry
import dev.justinsmith.lift.ui.resources.exercise_racked_lunge
import dev.justinsmith.lift.ui.resources.exercise_renegade_row
import dev.justinsmith.lift.ui.resources.exercise_reverse_lunge
import dev.justinsmith.lift.ui.resources.exercise_roll_up
import dev.justinsmith.lift.ui.resources.exercise_rolling_like_a_ball
import dev.justinsmith.lift.ui.resources.exercise_row
import dev.justinsmith.lift.ui.resources.exercise_saw
import dev.justinsmith.lift.ui.resources.exercise_scissors
import dev.justinsmith.lift.ui.resources.exercise_seal
import dev.justinsmith.lift.ui.resources.exercise_shoulder_bridge
import dev.justinsmith.lift.ui.resources.exercise_shoulder_circles
import dev.justinsmith.lift.ui.resources.exercise_shoulder_roll
import dev.justinsmith.lift.ui.resources.exercise_side_kick_series
import dev.justinsmith.lift.ui.resources.exercise_side_plank
import dev.justinsmith.lift.ui.resources.exercise_single_leg_circles
import dev.justinsmith.lift.ui.resources.exercise_single_leg_glute_bridge
import dev.justinsmith.lift.ui.resources.exercise_single_leg_kick
import dev.justinsmith.lift.ui.resources.exercise_single_leg_stretch
import dev.justinsmith.lift.ui.resources.exercise_sit_out
import dev.justinsmith.lift.ui.resources.exercise_sit_up
import dev.justinsmith.lift.ui.resources.exercise_snatch
import dev.justinsmith.lift.ui.resources.exercise_spinal_rock
import dev.justinsmith.lift.ui.resources.exercise_spine_stretch_forward
import dev.justinsmith.lift.ui.resources.exercise_split_squat
import dev.justinsmith.lift.ui.resources.exercise_step_up
import dev.justinsmith.lift.ui.resources.exercise_suitcase_carry
import dev.justinsmith.lift.ui.resources.exercise_swan
import dev.justinsmith.lift.ui.resources.exercise_swimming
import dev.justinsmith.lift.ui.resources.exercise_teaser
import dev.justinsmith.lift.ui.resources.exercise_technical_stand_up
import dev.justinsmith.lift.ui.resources.exercise_thread_the_needle
import dev.justinsmith.lift.ui.resources.exercise_thruster
import dev.justinsmith.lift.ui.resources.exercise_two_hand_swing
import dev.justinsmith.lift.ui.resources.exercise_walking_lunge
import dev.justinsmith.lift.ui.resources.exercise_wall_sit
import dev.justinsmith.lift.ui.resources.exercise_windmill
import dev.justinsmith.lift.ui.resources.exercise_worlds_greatest_stretch
import dev.justinsmith.lift.ui.resources.exercise_wrist_circles
import org.jetbrains.compose.resources.StringResource

/** A built-in exercise's name in the app's strings. */
@Suppress("detekt.LongMethod") // One arm for each built-in.
internal fun BuiltInExercise.label(): StringResource = when (this) {
    BuiltInExercise.TwoHandSwing -> Res.string.exercise_two_hand_swing
    BuiltInExercise.OneHandSwing -> Res.string.exercise_one_hand_swing
    BuiltInExercise.Clean -> Res.string.exercise_clean
    BuiltInExercise.Press -> Res.string.exercise_press
    BuiltInExercise.Snatch -> Res.string.exercise_snatch
    BuiltInExercise.GetUp -> Res.string.exercise_get_up
    BuiltInExercise.GobletSquat -> Res.string.exercise_goblet_squat
    BuiltInExercise.Row -> Res.string.exercise_row
    BuiltInExercise.Jerk -> Res.string.exercise_jerk
    BuiltInExercise.LongCycle -> Res.string.exercise_long_cycle
    BuiltInExercise.Halo -> Res.string.exercise_halo
    BuiltInExercise.FrontSquat -> Res.string.exercise_front_squat
    BuiltInExercise.ArmorBuildingComplex -> Res.string.exercise_armor_building_complex
    BuiltInExercise.Deadlift -> Res.string.exercise_deadlift
    BuiltInExercise.HighPull -> Res.string.exercise_high_pull
    BuiltInExercise.RackedLunge -> Res.string.exercise_racked_lunge
    BuiltInExercise.WalkingLunge -> Res.string.exercise_walking_lunge
    BuiltInExercise.RenegadeRow -> Res.string.exercise_renegade_row
    BuiltInExercise.KettlebellDeadBug -> Res.string.exercise_kettlebell_dead_bug
    BuiltInExercise.Windmill -> Res.string.exercise_windmill
    BuiltInExercise.BottomsUpPress -> Res.string.exercise_bottoms_up_press
    BuiltInExercise.IronCardio -> Res.string.exercise_iron_cardio
    BuiltInExercise.CleanAndPress -> Res.string.exercise_clean_and_press
    BuiltInExercise.Thruster -> Res.string.exercise_thruster
    BuiltInExercise.HalfSnatch -> Res.string.exercise_half_snatch
    BuiltInExercise.PushPress -> Res.string.exercise_push_press
    BuiltInExercise.FarmersWalk -> Res.string.exercise_farmers_walk
    BuiltInExercise.SuitcaseCarry -> Res.string.exercise_suitcase_carry
    BuiltInExercise.RackCarry -> Res.string.exercise_rack_carry
    BuiltInExercise.BottomsUpCarry -> Res.string.exercise_bottoms_up_carry
    BuiltInExercise.BarbellSnatch -> Res.string.exercise_barbell_snatch
    BuiltInExercise.BarbellCleanAndJerk -> Res.string.exercise_barbell_clean_and_jerk
    BuiltInExercise.BarbellClean -> Res.string.exercise_barbell_clean
    BuiltInExercise.BarbellJerk -> Res.string.exercise_barbell_jerk
    BuiltInExercise.BarbellPowerSnatch -> Res.string.exercise_barbell_power_snatch
    BuiltInExercise.BarbellPowerClean -> Res.string.exercise_barbell_power_clean
    BuiltInExercise.BarbellHangSnatch -> Res.string.exercise_barbell_hang_snatch
    BuiltInExercise.BarbellHangClean -> Res.string.exercise_barbell_hang_clean
    BuiltInExercise.BarbellSnatchPull -> Res.string.exercise_barbell_snatch_pull
    BuiltInExercise.BarbellCleanPull -> Res.string.exercise_barbell_clean_pull
    BuiltInExercise.BarbellOverheadSquat -> Res.string.exercise_barbell_overhead_squat
    BuiltInExercise.BarbellSnatchBalance -> Res.string.exercise_barbell_snatch_balance
    BuiltInExercise.BarbellPushPress -> Res.string.exercise_barbell_push_press
    BuiltInExercise.BarbellBackSquat -> Res.string.exercise_barbell_back_squat
    BuiltInExercise.BarbellFrontSquat -> Res.string.exercise_barbell_front_squat
    BuiltInExercise.BarbellDeadlift -> Res.string.exercise_barbell_deadlift
    BuiltInExercise.BarbellRomanianDeadlift -> Res.string.exercise_barbell_romanian_deadlift
    BuiltInExercise.BarbellBenchPress -> Res.string.exercise_barbell_bench_press
    BuiltInExercise.BarbellOverheadPress -> Res.string.exercise_barbell_overhead_press
    BuiltInExercise.BarbellRow -> Res.string.exercise_barbell_row
    BuiltInExercise.DumbbellGobletSquat -> Res.string.exercise_dumbbell_goblet_squat
    BuiltInExercise.DumbbellSplitSquat -> Res.string.exercise_dumbbell_split_squat
    BuiltInExercise.DumbbellStepUp -> Res.string.exercise_dumbbell_step_up
    BuiltInExercise.DumbbellRomanianDeadlift -> Res.string.exercise_dumbbell_romanian_deadlift
    BuiltInExercise.DumbbellBenchPress -> Res.string.exercise_dumbbell_bench_press
    BuiltInExercise.DumbbellFloorPress -> Res.string.exercise_dumbbell_floor_press
    BuiltInExercise.DumbbellOverheadPress -> Res.string.exercise_dumbbell_overhead_press
    BuiltInExercise.DumbbellRow -> Res.string.exercise_dumbbell_row
    BuiltInExercise.DumbbellCurl -> Res.string.exercise_dumbbell_curl
    BuiltInExercise.DumbbellLateralRaise -> Res.string.exercise_dumbbell_lateral_raise
    BuiltInExercise.DumbbellSnatch -> Res.string.exercise_dumbbell_snatch
    BuiltInExercise.DumbbellFarmersCarry -> Res.string.exercise_dumbbell_farmers_carry
    BuiltInExercise.PushUp -> Res.string.exercise_push_up
    BuiltInExercise.InclinePushUp -> Res.string.exercise_incline_push_up
    BuiltInExercise.PikePushUp -> Res.string.exercise_pike_push_up
    BuiltInExercise.BenchDip -> Res.string.exercise_bench_dip
    BuiltInExercise.PullUp -> Res.string.exercise_pull_up
    BuiltInExercise.ChinUp -> Res.string.exercise_chin_up
    BuiltInExercise.InvertedRow -> Res.string.exercise_inverted_row
    BuiltInExercise.AirSquat -> Res.string.exercise_air_squat
    BuiltInExercise.SplitSquat -> Res.string.exercise_split_squat
    BuiltInExercise.ReverseLunge -> Res.string.exercise_reverse_lunge
    BuiltInExercise.BulgarianSplitSquat -> Res.string.exercise_bulgarian_split_squat
    BuiltInExercise.StepUp -> Res.string.exercise_step_up
    BuiltInExercise.GluteBridge -> Res.string.exercise_glute_bridge
    BuiltInExercise.SingleLegGluteBridge -> Res.string.exercise_single_leg_glute_bridge
    BuiltInExercise.WallSit -> Res.string.exercise_wall_sit
    BuiltInExercise.CalfRaise -> Res.string.exercise_calf_raise
    BuiltInExercise.Plank -> Res.string.exercise_plank
    BuiltInExercise.SidePlank -> Res.string.exercise_side_plank
    BuiltInExercise.HollowHold -> Res.string.exercise_hollow_hold
    BuiltInExercise.DeadBug -> Res.string.exercise_dead_bug
    BuiltInExercise.Burpee -> Res.string.exercise_burpee
    BuiltInExercise.MountainClimber -> Res.string.exercise_mountain_climber
    BuiltInExercise.BandPullApart -> Res.string.exercise_band_pull_apart
    BuiltInExercise.BandFacePull -> Res.string.exercise_band_face_pull
    BuiltInExercise.BandSeatedRow -> Res.string.exercise_band_seated_row
    BuiltInExercise.BandLatPulldown -> Res.string.exercise_band_lat_pulldown
    BuiltInExercise.BandChestPress -> Res.string.exercise_band_chest_press
    BuiltInExercise.BandOverheadPress -> Res.string.exercise_band_overhead_press
    BuiltInExercise.BandBicepsCurl -> Res.string.exercise_band_biceps_curl
    BuiltInExercise.BandTricepsPushdown -> Res.string.exercise_band_triceps_pushdown
    BuiltInExercise.BandPallofPress -> Res.string.exercise_band_pallof_press
    BuiltInExercise.BandWoodchop -> Res.string.exercise_band_woodchop
    BuiltInExercise.BandSquat -> Res.string.exercise_band_squat
    BuiltInExercise.BandGoodMorning -> Res.string.exercise_band_good_morning
    BuiltInExercise.BandGluteBridge -> Res.string.exercise_band_glute_bridge
    BuiltInExercise.BandLateralWalk -> Res.string.exercise_band_lateral_walk
    BuiltInExercise.BandClamshell -> Res.string.exercise_band_clamshell
    BuiltInExercise.Hundred -> Res.string.exercise_hundred
    BuiltInExercise.RollUp -> Res.string.exercise_roll_up
    BuiltInExercise.SingleLegCircles -> Res.string.exercise_single_leg_circles
    BuiltInExercise.RollingLikeABall -> Res.string.exercise_rolling_like_a_ball
    BuiltInExercise.SingleLegStretch -> Res.string.exercise_single_leg_stretch
    BuiltInExercise.DoubleLegStretch -> Res.string.exercise_double_leg_stretch
    BuiltInExercise.Scissors -> Res.string.exercise_scissors
    BuiltInExercise.CrissCross -> Res.string.exercise_criss_cross
    BuiltInExercise.SpineStretchForward -> Res.string.exercise_spine_stretch_forward
    BuiltInExercise.Saw -> Res.string.exercise_saw
    BuiltInExercise.Swan -> Res.string.exercise_swan
    BuiltInExercise.SingleLegKick -> Res.string.exercise_single_leg_kick
    BuiltInExercise.SideKickSeries -> Res.string.exercise_side_kick_series
    BuiltInExercise.Teaser -> Res.string.exercise_teaser
    BuiltInExercise.Swimming -> Res.string.exercise_swimming
    BuiltInExercise.ShoulderBridge -> Res.string.exercise_shoulder_bridge
    BuiltInExercise.Seal -> Res.string.exercise_seal
    BuiltInExercise.LegPullFront -> Res.string.exercise_leg_pull_front
    BuiltInExercise.HipSwitch -> Res.string.exercise_hip_switch
    BuiltInExercise.HipFlexorLunge -> Res.string.exercise_hip_flexor_lunge
    BuiltInExercise.DeepSquat -> Res.string.exercise_deep_squat
    BuiltInExercise.WorldsGreatestStretch -> Res.string.exercise_worlds_greatest_stretch
    BuiltInExercise.ThreadTheNeedle -> Res.string.exercise_thread_the_needle
    BuiltInExercise.ShoulderCircles -> Res.string.exercise_shoulder_circles
    BuiltInExercise.WristCircles -> Res.string.exercise_wrist_circles
    BuiltInExercise.PalmsDownFingersBack -> Res.string.exercise_palms_down_fingers_back
    BuiltInExercise.BacksOfTheHands -> Res.string.exercise_backs_of_the_hands
    BuiltInExercise.FingerPulls -> Res.string.exercise_finger_pulls
    BuiltInExercise.ForearmStretch -> Res.string.exercise_forearm_stretch
    BuiltInExercise.CatCow -> Res.string.exercise_cat_cow
    BuiltInExercise.ChildsPose -> Res.string.exercise_childs_pose
    BuiltInExercise.Cobra -> Res.string.exercise_cobra
    BuiltInExercise.DownwardDog -> Res.string.exercise_downward_dog
    BuiltInExercise.HalfSplit -> Res.string.exercise_half_split
    BuiltInExercise.ForwardFold -> Res.string.exercise_forward_fold
    BuiltInExercise.Pigeon -> Res.string.exercise_pigeon
    BuiltInExercise.LyingTwist -> Res.string.exercise_lying_twist
    BuiltInExercise.SpinalRock -> Res.string.exercise_spinal_rock
    BuiltInExercise.ShoulderRoll -> Res.string.exercise_shoulder_roll
    BuiltInExercise.SitUp -> Res.string.exercise_sit_up
    BuiltInExercise.CrossVUp -> Res.string.exercise_cross_v_up
    BuiltInExercise.HipEscape -> Res.string.exercise_hip_escape
    BuiltInExercise.BridgeAndRoll -> Res.string.exercise_bridge_and_roll
    BuiltInExercise.TechnicalStandUp -> Res.string.exercise_technical_stand_up
    BuiltInExercise.SitOut -> Res.string.exercise_sit_out
    BuiltInExercise.Butterfly -> Res.string.exercise_butterfly
    BuiltInExercise.FrogStretch -> Res.string.exercise_frog_stretch
}
