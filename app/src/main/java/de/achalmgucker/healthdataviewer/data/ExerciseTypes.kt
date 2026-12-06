package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
import androidx.health.connect.client.records.ExerciseSegment as S
import androidx.health.connect.client.records.ExerciseSessionRecord as E
import de.achalmgucker.healthdataviewer.R

/**
 * Anzeigenamen der Sportarten aus Health Connect.
 *
 * Nicht aufgeführte Sportarten werden als „Training (Typ n)“ angezeigt; die Nummer lässt sich
 * in der Health-Connect-Dokumentation (`ExerciseSessionRecord.EXERCISE_TYPE_*`) nachschlagen.
 */
object ExerciseTypes {

    private val names: Map<Int, Int> = mapOf(
        E.EXERCISE_TYPE_OTHER_WORKOUT to R.string.exercise_other,
        E.EXERCISE_TYPE_RUNNING to R.string.exercise_running,
        E.EXERCISE_TYPE_RUNNING_TREADMILL to R.string.exercise_running_treadmill,
        E.EXERCISE_TYPE_WALKING to R.string.exercise_walking,
        E.EXERCISE_TYPE_HIKING to R.string.exercise_hiking,
        E.EXERCISE_TYPE_BIKING to R.string.exercise_biking,
        E.EXERCISE_TYPE_BIKING_STATIONARY to R.string.exercise_biking_stationary,
        E.EXERCISE_TYPE_SWIMMING_POOL to R.string.exercise_swimming_pool,
        E.EXERCISE_TYPE_SWIMMING_OPEN_WATER to R.string.exercise_swimming_open_water,
        E.EXERCISE_TYPE_ROWING to R.string.exercise_rowing,
        E.EXERCISE_TYPE_ROWING_MACHINE to R.string.exercise_rowing_machine,
        E.EXERCISE_TYPE_ELLIPTICAL to R.string.exercise_elliptical,
        E.EXERCISE_TYPE_STAIR_CLIMBING to R.string.exercise_stair_climbing,
        E.EXERCISE_TYPE_STAIR_CLIMBING_MACHINE to R.string.exercise_stair_climbing_machine,
        E.EXERCISE_TYPE_STRENGTH_TRAINING to R.string.exercise_strength_training,
        E.EXERCISE_TYPE_WEIGHTLIFTING to R.string.exercise_weightlifting,
        E.EXERCISE_TYPE_CALISTHENICS to R.string.exercise_calisthenics,
        E.EXERCISE_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to R.string.exercise_hiit,
        E.EXERCISE_TYPE_YOGA to R.string.exercise_yoga,
        E.EXERCISE_TYPE_PILATES to R.string.exercise_pilates,
        E.EXERCISE_TYPE_STRETCHING to R.string.exercise_stretching,
        E.EXERCISE_TYPE_DANCING to R.string.exercise_dancing,
        E.EXERCISE_TYPE_SOCCER to R.string.exercise_soccer,
        E.EXERCISE_TYPE_BASKETBALL to R.string.exercise_basketball,
        E.EXERCISE_TYPE_VOLLEYBALL to R.string.exercise_volleyball,
        E.EXERCISE_TYPE_TENNIS to R.string.exercise_tennis,
        E.EXERCISE_TYPE_TABLE_TENNIS to R.string.exercise_table_tennis,
        E.EXERCISE_TYPE_BADMINTON to R.string.exercise_badminton,
        E.EXERCISE_TYPE_GOLF to R.string.exercise_golf,
        E.EXERCISE_TYPE_SKIING to R.string.exercise_skiing,
        E.EXERCISE_TYPE_SNOWBOARDING to R.string.exercise_snowboarding,
        E.EXERCISE_TYPE_BOXING to R.string.exercise_boxing,
        E.EXERCISE_TYPE_MARTIAL_ARTS to R.string.exercise_martial_arts,
    )

    /** String-Ressource der Sportart oder `null`, wenn sie nicht übersetzt ist. */
    @StringRes
    fun labelRes(exerciseType: Int): Int? = names[exerciseType]

    private val segmentNames: Map<Int, Int> = mapOf(
        S.EXERCISE_SEGMENT_TYPE_ARM_CURL to R.string.segment_arm_curl,
        S.EXERCISE_SEGMENT_TYPE_BACK_EXTENSION to R.string.segment_back_extension,
        S.EXERCISE_SEGMENT_TYPE_BALL_SLAM to R.string.segment_ball_slam,
        S.EXERCISE_SEGMENT_TYPE_BARBELL_SHOULDER_PRESS to R.string.segment_barbell_shoulder_press,
        S.EXERCISE_SEGMENT_TYPE_BENCH_PRESS to R.string.segment_bench_press,
        S.EXERCISE_SEGMENT_TYPE_BENCH_SIT_UP to R.string.segment_bench_sit_up,
        S.EXERCISE_SEGMENT_TYPE_BIKING to R.string.segment_biking,
        S.EXERCISE_SEGMENT_TYPE_BIKING_STATIONARY to R.string.segment_biking_stationary,
        S.EXERCISE_SEGMENT_TYPE_BURPEE to R.string.segment_burpee,
        S.EXERCISE_SEGMENT_TYPE_CRUNCH to R.string.segment_crunch,
        S.EXERCISE_SEGMENT_TYPE_DEADLIFT to R.string.segment_deadlift,
        S.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION to R.string.segment_double_arm_triceps_extension,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_CURL_LEFT_ARM to R.string.segment_dumbbell_curl_left_arm,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_CURL_RIGHT_ARM to R.string.segment_dumbbell_curl_right_arm,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_FRONT_RAISE to R.string.segment_dumbbell_front_raise,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_LATERAL_RAISE to R.string.segment_dumbbell_lateral_raise,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_ROW to R.string.segment_dumbbell_row,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_TRICEPS_EXTENSION_LEFT_ARM to R.string.segment_dumbbell_triceps_extension_left_arm,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_TRICEPS_EXTENSION_RIGHT_ARM to R.string.segment_dumbbell_triceps_extension_right_arm,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_TRICEPS_EXTENSION_TWO_ARM to R.string.segment_dumbbell_triceps_extension_two_arm,
        S.EXERCISE_SEGMENT_TYPE_ELLIPTICAL to R.string.segment_elliptical,
        S.EXERCISE_SEGMENT_TYPE_FORWARD_TWIST to R.string.segment_forward_twist,
        S.EXERCISE_SEGMENT_TYPE_FRONT_RAISE to R.string.segment_front_raise,
        S.EXERCISE_SEGMENT_TYPE_HIGH_INTENSITY_INTERVAL_TRAINING to R.string.segment_hiit,
        S.EXERCISE_SEGMENT_TYPE_HIP_THRUST to R.string.segment_hip_thrust,
        S.EXERCISE_SEGMENT_TYPE_HULA_HOOP to R.string.segment_hula_hoop,
        S.EXERCISE_SEGMENT_TYPE_JUMPING_JACK to R.string.segment_jumping_jack,
        S.EXERCISE_SEGMENT_TYPE_JUMP_ROPE to R.string.segment_jump_rope,
        S.EXERCISE_SEGMENT_TYPE_KETTLEBELL_SWING to R.string.segment_kettlebell_swing,
        S.EXERCISE_SEGMENT_TYPE_LATERAL_RAISE to R.string.segment_lateral_raise,
        S.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN to R.string.segment_lat_pull_down,
        S.EXERCISE_SEGMENT_TYPE_LEG_CURL to R.string.segment_leg_curl,
        S.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION to R.string.segment_leg_extension,
        S.EXERCISE_SEGMENT_TYPE_LEG_PRESS to R.string.segment_leg_press,
        S.EXERCISE_SEGMENT_TYPE_LEG_RAISE to R.string.segment_leg_raise,
        S.EXERCISE_SEGMENT_TYPE_LUNGE to R.string.segment_lunge,
        S.EXERCISE_SEGMENT_TYPE_MOUNTAIN_CLIMBER to R.string.segment_mountain_climber,
        S.EXERCISE_SEGMENT_TYPE_OTHER_WORKOUT to R.string.segment_other_workout,
        S.EXERCISE_SEGMENT_TYPE_PAUSE to R.string.segment_pause,
        S.EXERCISE_SEGMENT_TYPE_PILATES to R.string.segment_pilates,
        S.EXERCISE_SEGMENT_TYPE_PLANK to R.string.segment_plank,
        S.EXERCISE_SEGMENT_TYPE_PULL_UP to R.string.segment_pull_up,
        S.EXERCISE_SEGMENT_TYPE_PUNCH to R.string.segment_punch,
        S.EXERCISE_SEGMENT_TYPE_REST to R.string.segment_rest,
        S.EXERCISE_SEGMENT_TYPE_ROWING_MACHINE to R.string.segment_rowing_machine,
        S.EXERCISE_SEGMENT_TYPE_RUNNING to R.string.segment_running,
        S.EXERCISE_SEGMENT_TYPE_RUNNING_TREADMILL to R.string.segment_running_treadmill,
        S.EXERCISE_SEGMENT_TYPE_SHOULDER_PRESS to R.string.segment_shoulder_press,
        S.EXERCISE_SEGMENT_TYPE_SINGLE_ARM_TRICEPS_EXTENSION to R.string.segment_single_arm_triceps_extension,
        S.EXERCISE_SEGMENT_TYPE_SIT_UP to R.string.segment_sit_up,
        S.EXERCISE_SEGMENT_TYPE_SQUAT to R.string.segment_squat,
        S.EXERCISE_SEGMENT_TYPE_STAIR_CLIMBING to R.string.segment_stair_climbing,
        S.EXERCISE_SEGMENT_TYPE_STAIR_CLIMBING_MACHINE to R.string.segment_stair_climbing_machine,
        S.EXERCISE_SEGMENT_TYPE_STRETCHING to R.string.segment_stretching,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_BACKSTROKE to R.string.segment_swimming_backstroke,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_BREASTSTROKE to R.string.segment_swimming_breaststroke,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_BUTTERFLY to R.string.segment_swimming_butterfly,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_FREESTYLE to R.string.segment_swimming_freestyle,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_MIXED to R.string.segment_swimming_mixed,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_OPEN_WATER to R.string.segment_swimming_open_water,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_OTHER to R.string.segment_swimming_other,
        S.EXERCISE_SEGMENT_TYPE_SWIMMING_POOL to R.string.segment_swimming_pool,
        S.EXERCISE_SEGMENT_TYPE_UPPER_TWIST to R.string.segment_upper_twist,
        S.EXERCISE_SEGMENT_TYPE_WALKING to R.string.segment_walking,
        S.EXERCISE_SEGMENT_TYPE_WEIGHTLIFTING to R.string.segment_weightlifting,
        S.EXERCISE_SEGMENT_TYPE_WHEELCHAIR to R.string.segment_wheelchair,
        S.EXERCISE_SEGMENT_TYPE_YOGA to R.string.segment_yoga,
    )

    /**
     * String-Ressource der Abschnittsart (`ExerciseSegment.EXERCISE_SEGMENT_TYPE_*`) oder `null`
     * für unbekannte Arten.
     */
    @StringRes
    fun segmentLabelRes(segmentType: Int): Int? = segmentNames[segmentType]

    private val RESTING_SEGMENTS = setOf(S.EXERCISE_SEGMENT_TYPE_PAUSE, S.EXERCISE_SEGMENT_TYPE_REST)

    /** Ob der Abschnitt eine Pause oder Erholung ist (wird grau und zurückhaltender gezeigt). */
    fun isRestingSegment(segmentType: Int): Boolean = segmentType in RESTING_SEGMENTS

    /**
     * Abschnittsarten, bei denen Wiederholungen eine Bedeutung haben (Kraft- und
     * Körpergewichtsübungen). Bei Ausdauer-Abschnitten und Pausen setzen manche Apps
     * (z. B. OHealth) die Wiederholungen pauschal auf 1; sie werden dort nicht angezeigt.
     */
    private val COUNTABLE_SEGMENTS = setOf(
        S.EXERCISE_SEGMENT_TYPE_ARM_CURL, S.EXERCISE_SEGMENT_TYPE_BACK_EXTENSION, S.EXERCISE_SEGMENT_TYPE_BALL_SLAM,
        S.EXERCISE_SEGMENT_TYPE_BARBELL_SHOULDER_PRESS, S.EXERCISE_SEGMENT_TYPE_BENCH_PRESS,
        S.EXERCISE_SEGMENT_TYPE_BENCH_SIT_UP, S.EXERCISE_SEGMENT_TYPE_BURPEE, S.EXERCISE_SEGMENT_TYPE_CRUNCH,
        S.EXERCISE_SEGMENT_TYPE_DEADLIFT, S.EXERCISE_SEGMENT_TYPE_DOUBLE_ARM_TRICEPS_EXTENSION,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_CURL_LEFT_ARM, S.EXERCISE_SEGMENT_TYPE_DUMBBELL_CURL_RIGHT_ARM,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_FRONT_RAISE, S.EXERCISE_SEGMENT_TYPE_DUMBBELL_LATERAL_RAISE,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_ROW, S.EXERCISE_SEGMENT_TYPE_DUMBBELL_TRICEPS_EXTENSION_LEFT_ARM,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_TRICEPS_EXTENSION_RIGHT_ARM,
        S.EXERCISE_SEGMENT_TYPE_DUMBBELL_TRICEPS_EXTENSION_TWO_ARM, S.EXERCISE_SEGMENT_TYPE_FORWARD_TWIST,
        S.EXERCISE_SEGMENT_TYPE_FRONT_RAISE, S.EXERCISE_SEGMENT_TYPE_HIP_THRUST, S.EXERCISE_SEGMENT_TYPE_JUMPING_JACK,
        S.EXERCISE_SEGMENT_TYPE_JUMP_ROPE, S.EXERCISE_SEGMENT_TYPE_KETTLEBELL_SWING,
        S.EXERCISE_SEGMENT_TYPE_LATERAL_RAISE, S.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN, S.EXERCISE_SEGMENT_TYPE_LEG_CURL,
        S.EXERCISE_SEGMENT_TYPE_LEG_EXTENSION, S.EXERCISE_SEGMENT_TYPE_LEG_PRESS, S.EXERCISE_SEGMENT_TYPE_LEG_RAISE,
        S.EXERCISE_SEGMENT_TYPE_LUNGE, S.EXERCISE_SEGMENT_TYPE_MOUNTAIN_CLIMBER, S.EXERCISE_SEGMENT_TYPE_PULL_UP,
        S.EXERCISE_SEGMENT_TYPE_PUNCH, S.EXERCISE_SEGMENT_TYPE_SHOULDER_PRESS,
        S.EXERCISE_SEGMENT_TYPE_SINGLE_ARM_TRICEPS_EXTENSION, S.EXERCISE_SEGMENT_TYPE_SIT_UP,
        S.EXERCISE_SEGMENT_TYPE_SQUAT, S.EXERCISE_SEGMENT_TYPE_UPPER_TWIST, S.EXERCISE_SEGMENT_TYPE_WEIGHTLIFTING,
    )

    /** Ob Wiederholungen bei dieser Abschnittsart sinnvoll sind (siehe [COUNTABLE_SEGMENTS]). */
    fun hasRepetitions(segmentType: Int): Boolean = segmentType in COUNTABLE_SEGMENTS
}
