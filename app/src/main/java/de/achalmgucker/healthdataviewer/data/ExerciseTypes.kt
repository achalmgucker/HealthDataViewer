package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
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
}
