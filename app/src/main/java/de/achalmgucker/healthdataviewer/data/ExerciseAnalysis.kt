package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.ExerciseSessionRecord as E
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * A segment of a workout, e.g. a set of bench presses or a pause.
 *
 * @property type `ExerciseSegment.EXERCISE_SEGMENT_TYPE_*` constant.
 * @property repetitions Number of repetitions; 0 if the source app does not provide any.
 */
data class ExerciseSegmentInfo(
    val start: Instant,
    val end: Instant,
    val type: Int,
    val repetitions: Int,
) {
    val duration: Duration get() = Duration.between(start, end)
}

/** Segments of one type within a workout, see [ExerciseAnalysis.segmentSummary]. */
data class SegmentTypeSummary(val type: Int, val count: Int, val total: Duration, val repetitions: Int)

/** A lap of a workout; [lengthMeters] is `null` if the source app does not provide a length. */
data class ExerciseLapInfo(
    val start: Instant,
    val end: Instant,
    val lengthMeters: Double?,
) {
    val duration: Duration get() = Duration.between(start, end)
}

/** The data read for the detail view of a workout. */
data class ExerciseDetails(
    val session: ExerciseInterval,
    /** Heart rate samples during the workout, sorted by time. */
    val heartRate: List<DataPoint>,
    val distanceKm: Double?,
    val activeKcal: Double?,
    val steps: Long?,
    /** Data types that could not be read for lack of permission. */
    val missingMetrics: Set<HealthMetric>,
    val route: RouteState = RouteState.NoData,
    /** Segments (exercises, pauses) in chronological order; empty if the source app provides none. */
    val segments: List<ExerciseSegmentInfo> = emptyList(),
    /** Laps in chronological order; empty if the source app provides none. */
    val laps: List<ExerciseLapInfo> = emptyList(),
)

/** Pure analysis logic for workouts (testable without Health Connect). */
object ExerciseAnalysis {

    /** Lower bounds of heart rate zones 1–5 as a fraction of the maximum heart rate (5-zone model). */
    val ZONE_LOWER_BOUNDS = listOf(0.5, 0.6, 0.7, 0.8, 0.9)

    /** Longer gaps between two heart rate samples count as missing data and belong to no zone. */
    val MAX_SAMPLE_GAP: Duration = Duration.ofMinutes(2)

    /** Valid range for an entered maximum heart rate. */
    val MAX_HEART_RATE_RANGE = 100..230

    /** Heart rate zone of a value: 0 = below zone 1, otherwise 1–5. */
    fun zoneOf(bpm: Double, maxHeartRate: Int): Int = ZONE_LOWER_BOUNDS.count { bpm >= it * maxHeartRate }

    /** Heart rate range of zone [zone] (1–5) in bpm, both ends inclusive. */
    fun zoneRange(zone: Int, maxHeartRate: Int): IntRange {
        require(zone in 1..5)
        val lower = (ZONE_LOWER_BOUNDS[zone - 1] * maxHeartRate).roundToInt()
        val upper = if (zone == 5) maxHeartRate else (ZONE_LOWER_BOUNDS[zone] * maxHeartRate).roundToInt() - 1
        return lower..upper
    }

    /**
     * Time in the heart rate zones; index 0 = below zone 1, index 1–5 = zone 1–5.
     *
     * Each sample is valid until the next one (the last one until [end]). Gaps longer than
     * [maxGap] count as missing data and are not counted.
     */
    fun timeInZones(
        samples: List<DataPoint>,
        maxHeartRate: Int,
        end: Instant,
        maxGap: Duration = MAX_SAMPLE_GAP,
    ): List<Duration> {
        val result = MutableList(6) { Duration.ZERO }
        samples.forEachIndexed { index, sample ->
            val next = samples.getOrNull(index + 1)?.time ?: end
            val span = Duration.between(sample.time, next)
            if (!span.isNegative && span <= maxGap) {
                val zone = zoneOf(sample.value, maxHeartRate)
                result[zone] = result[zone] + span
            }
        }
        return result
    }

    /** Pace as time per kilometer; `null` for (almost) no distance. */
    fun pacePerKm(distanceKm: Double, duration: Duration): Duration? =
        if (distanceKm < 0.05) null else Duration.ofSeconds((duration.seconds / distanceKm).roundToLong())

    /** Average speed in km/h; `null` for (almost) no distance or duration. */
    fun speedKmh(distanceKm: Double, duration: Duration): Double? =
        if (distanceKm < 0.05 || duration.seconds <= 0) null else distanceKm / (duration.seconds / 3600.0)

    private val PACE_TYPES = setOf(
        E.EXERCISE_TYPE_RUNNING,
        E.EXERCISE_TYPE_RUNNING_TREADMILL,
        E.EXERCISE_TYPE_WALKING,
        E.EXERCISE_TYPE_HIKING,
    )

    /** Whether pace (min/km) rather than speed (km/h) is customary for this exercise type. */
    fun usesPace(exerciseType: Int): Boolean = exerciseType in PACE_TYPES

    private val OUTDOOR_TYPES = setOf(
        E.EXERCISE_TYPE_RUNNING,
        E.EXERCISE_TYPE_WALKING,
        E.EXERCISE_TYPE_HIKING,
        E.EXERCISE_TYPE_BIKING,
        E.EXERCISE_TYPE_ROWING,
        E.EXERCISE_TYPE_SWIMMING_OPEN_WATER,
        E.EXERCISE_TYPE_SKIING,
        E.EXERCISE_TYPE_SNOWBOARDING,
        E.EXERCISE_TYPE_GOLF,
    )

    /**
     * Whether a GPS route is usually recorded for this exercise type. If it is missing, the
     * detail view shows a note instead of silently omitting the "Route" section.
     */
    fun expectsRoute(exerciseType: Int): Boolean = exerciseType in OUTDOOR_TYPES

    /** First and last day of the week containing [date]. */
    fun weekOf(date: LocalDate, firstDayOfWeek: DayOfWeek): Pair<LocalDate, LocalDate> {
        val start = date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        return start to start.plusDays(6)
    }

    /**
     * Number and total duration of the workouts starting between [from] and [to] (inclusive).
     * As in the day view, a workout counts towards the day on which it starts.
     */
    fun summarize(sessions: List<ExerciseInterval>, from: LocalDate, to: LocalDate, zone: ZoneId): ExerciseSummary {
        val inRange = sessions.filter { it.start.atZone(zone).toLocalDate() in from..to }
        return ExerciseSummary(
            from = from,
            to = to,
            count = inRange.size,
            total = inRange.fold(Duration.ZERO) { acc, s -> acc + s.duration },
        )
    }

    /**
     * Average heart rate from [start] to [end] (start inclusive, end exclusive) as the plain
     * mean of the samples; `null` without samples in this period.
     */
    fun averageHeartRate(samples: List<DataPoint>, start: Instant, end: Instant): Double? =
        samples.filter { !it.time.isBefore(start) && it.time.isBefore(end) }
            .map { it.value }
            .takeIf { it.isNotEmpty() }
            ?.average()

    /** Repetitions of a segment; 0 for types where they are meaningless (walking, pause …). */
    fun repetitionsOf(segment: ExerciseSegmentInfo): Int =
        if (ExerciseTypes.hasRepetitions(segment.type)) segment.repetitions else 0

    /** Sum of the (meaningful) repetitions of all segments, see [repetitionsOf]. */
    fun totalRepetitions(segments: List<ExerciseSegmentInfo>): Int = segments.sumOf { repetitionsOf(it) }

    /**
     * Summary of the segments per type: count, total duration and repetitions. Activity first
     * (by total duration, descending), pauses and rest at the end.
     */
    fun segmentSummary(segments: List<ExerciseSegmentInfo>): List<SegmentTypeSummary> =
        segments.groupBy { it.type }
            .map { (type, list) ->
                SegmentTypeSummary(
                    type = type,
                    count = list.size,
                    total = list.fold(Duration.ZERO) { acc, s -> acc + s.duration },
                    repetitions = list.sumOf { repetitionsOf(it) },
                )
            }
            .sortedWith(compareBy<SegmentTypeSummary> { ExerciseTypes.isRestingSegment(it.type) }.thenByDescending { it.total })

    /**
     * x-axis labels in minutes since start: 0 and multiples of a round step, at most
     * [maxLabels] values.
     */
    fun axisMinutes(total: Duration, maxLabels: Int = 6): List<Long> {
        val minutes = total.toMinutes()
        val step = listOf(1L, 2, 5, 10, 15, 20, 30, 60, 90, 120, 180, 240, 360)
            .firstOrNull { minutes / it + 1 <= maxLabels }
            ?: (minutes / (maxLabels - 1) + 1)
        return (0L..minutes step step).toList()
    }
}
