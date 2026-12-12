package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** A single measurement at a point in time. */
data class DataPoint(val time: Instant, val value: Double)

/** A series of measurements; [nameRes] is only set if a data type has several series (e.g. blood pressure). */
data class Series(
    val points: List<DataPoint>,
    @StringRes val nameRes: Int? = null,
)

/** Simple statistics of a series. */
data class Stats(val min: Double, val max: Double, val average: Double, val count: Int) {
    companion object {
        /** Returns `null` for an empty list. */
        fun of(values: List<Double>): Stats? {
            if (values.isEmpty()) return null
            return Stats(
                min = values.min(),
                max = values.max(),
                average = values.sum() / values.size,
                count = values.size,
            )
        }
    }
}

/**
 * A sleep session with start and end.
 *
 * @property stages Sleep stages, clipped to the session and sorted; empty if the writing app
 *   provides no stages.
 * @property respiratoryRate Respiratory rate (breaths per minute) during the session, sorted by
 *   time; empty without measurements or without permission.
 */
data class SleepInterval(
    val start: Instant,
    val end: Instant,
    val stages: List<SleepStage> = emptyList(),
    val respiratoryRate: List<DataPoint> = emptyList(),
) {
    val duration: Duration get() = Duration.between(start, end)
}

/**
 * A workout session.
 *
 * @property exerciseType Exercise type as `ExerciseSessionRecord.EXERCISE_TYPE_*` constant.
 * @property title Optional title assigned by the writing app.
 * @property sourcePackage Package name of the app that wrote the workout to Health Connect.
 * @property id ID of the record in Health Connect (for the route and the consent dialog).
 */
data class ExerciseInterval(
    val start: Instant,
    val end: Instant,
    val exerciseType: Int,
    val title: String?,
    val sourcePackage: String,
    val id: String = "",
) {
    val duration: Duration get() = Duration.between(start, end)
}

/** Workout totals for the period from [from] to [to] (calendar days, both inclusive). */
data class ExerciseSummary(
    val from: LocalDate,
    val to: LocalDate,
    val count: Int,
    val total: Duration,
)

/** The data of one data type read for a day. */
sealed interface MetricData {
    val metric: HealthMetric

    /** Individual measurements (heart rate, weight, blood pressure …). */
    data class Samples(
        override val metric: HealthMetric,
        val series: List<Series>,
    ) : MetricData {
        val pointCount: Int get() = series.maxOfOrNull { it.points.size } ?: 0
    }

    /** Values summed over periods (steps, distance, calories) with hourly values. */
    data class Cumulative(
        override val metric: HealthMetric,
        val total: Double,
        val hourly: List<DataPoint>,
    ) : MetricData {
        /** Number of hours in which something was actually recorded. */
        val activeHours: Int get() = hourly.count { it.value > 0.0 }
    }

    /** Sleep sessions ending on this day. */
    data class Sleep(
        override val metric: HealthMetric,
        val sessions: List<SleepInterval>,
    ) : MetricData {
        val total: Duration get() = sessions.fold(Duration.ZERO) { acc, s -> acc + s.duration }
    }

    /**
     * Workouts starting on this day, plus the totals of the week and the month containing
     * the day.
     */
    data class Exercise(
        override val metric: HealthMetric,
        val sessions: List<ExerciseInterval>,
        val week: ExerciseSummary,
        val month: ExerciseSummary,
    ) : MetricData {
        val total: Duration get() = sessions.fold(Duration.ZERO) { acc, s -> acc + s.duration }
    }
}

/** Whether there actually is data for a data type. */
fun MetricData.hasData(): Boolean = when (this) {
    is MetricData.Samples -> series.any { it.points.isNotEmpty() }
    is MetricData.Cumulative -> total > 0.0
    is MetricData.Sleep -> sessions.isNotEmpty()
    is MetricData.Exercise -> sessions.isNotEmpty() || week.count > 0 || month.count > 0
}
