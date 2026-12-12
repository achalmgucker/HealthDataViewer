package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.aggregate.AggregateMetric
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.request.AggregateGroupByDurationRequest
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import de.achalmgucker.healthdataviewer.R
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.Period
import java.time.YearMonth
import java.time.ZoneId
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.reflect.KClass

/** Reads the data of one data type for a day from Health Connect. */
fun interface MetricReader {
    suspend fun read(client: HealthConnectClient, metric: HealthMetric, day: DayRange): MetricData
}

/** Determines on which days of a month there is data of a data type (for the calendar). */
fun interface PresenceReader {
    suspend fun daysWithData(client: HealthConnectClient, month: YearMonth, zone: ZoneId): Set<LocalDate>
}

/** Reusable readers for the different kinds of Health Connect data. */
internal object MetricReaders {

    /** Reads all records of a type in the time range, including all result pages. */
    private suspend fun <T : Record> readAll(
        client: HealthConnectClient,
        type: KClass<T>,
        filter: TimeRangeFilter,
    ): List<T> {
        val result = mutableListOf<T>()
        var pageToken: String? = null
        do {
            val response = client.readRecords(
                ReadRecordsRequest(recordType = type, timeRangeFilter = filter, pageToken = pageToken)
            )
            result += response.records
            pageToken = response.pageToken
        } while (!pageToken.isNullOrEmpty())
        return result
    }

    private fun DayRange.filter() = TimeRangeFilter.between(start, end)

    /** Records with exactly one point in time and one value (weight, resting heart rate, SpO₂ …). */
    fun <T : Record> instantSamples(
        type: KClass<T>,
        time: (T) -> Instant,
        value: (T) -> Double,
    ) = MetricReader { client, metric, day ->
        val points = readAll(client, type, day.filter())
            .map { DataPoint(time(it), value(it)) }
            .filter { it.time in day }
            .sortedBy { it.time }
        MetricData.Samples(metric, listOf(Series(points)))
    }

    /** Heart rate: each record contains a series of samples, which are displayed individually. */
    val heartRate = MetricReader { client, metric, day ->
        MetricData.Samples(metric, listOf(Series(heartRateSamples(client, day.start, day.end))))
    }

    /** All heart rate samples in the range [start, end), sorted by time. */
    suspend fun heartRateSamples(client: HealthConnectClient, start: Instant, end: Instant): List<DataPoint> =
        readAll(client, HeartRateRecord::class, TimeRangeFilter.between(start, end))
            .flatMap { it.samples }
            .filter { !it.time.isBefore(start) && it.time.isBefore(end) }
            .map { DataPoint(it.time, it.beatsPerMinute.toDouble()) }
            .distinct()
            .sortedBy { it.time }

    /** Blood pressure: two series (systolic, diastolic) with shared points in time. */
    val bloodPressure = MetricReader { client, metric, day ->
        val records = readAll(client, BloodPressureRecord::class, day.filter())
            .filter { it.time in day }
            .sortedBy { it.time }
        MetricData.Samples(
            metric,
            listOf(
                Series(records.map { DataPoint(it.time, it.systolic.inMillimetersOfMercury) }, R.string.series_systolic),
                Series(records.map { DataPoint(it.time, it.diastolic.inMillimetersOfMercury) }, R.string.series_diastolic),
            ),
        )
    }

    /**
     * Values summed over periods: the daily total comes from [HealthConnectClient.aggregate]
     * (Health Connect removes duplicates from several sources), the course from hourly grouped
     * aggregates.
     */
    fun <M : Any> cumulative(
        aggregate: AggregateMetric<M>,
        toDouble: (M) -> Double,
    ) = MetricReader { client, metric, day ->
        val filter = day.filter()
        val total = client.aggregate(AggregateRequest(setOf(aggregate), filter))[aggregate]
            ?.let(toDouble) ?: 0.0
        val groups = client.aggregateGroupByDuration(
            AggregateGroupByDurationRequest(setOf(aggregate), filter, Duration.ofHours(1))
        )
        val buckets = groups.map { DataPoint(it.startTime, it.result[aggregate]?.let(toDouble) ?: 0.0) }
        MetricData.Cumulative(metric, total, HourlyBuckets.fill(day, buckets, until = Instant.now()))
    }

    /**
     * Sleep is assigned to the day on which the session ends (the night before that day).
     * Reading therefore starts on the previous day.
     */
    val sleep = MetricReader { client, metric, day ->
        val filter = TimeRangeFilter.between(day.start.minus(Duration.ofDays(1)), day.end)
        val sessions = readAll(client, SleepSessionRecord::class, filter)
            .filter { it.endTime.isAfter(day.start) && !it.endTime.isAfter(day.end) }
            .map { record ->
                val stages = record.stages.mapNotNull { stage ->
                    SleepAnalysis.levelOf(stage.stage)?.let { SleepStage(stage.startTime, stage.endTime, it) }
                }
                SleepInterval(record.startTime, record.endTime, SleepAnalysis.clip(stages, record.startTime, record.endTime))
            }
            // Show the same session from several sources only once, preferably the one with stages.
            .sortedByDescending { it.stages.size }
            .distinctBy { it.start to it.end }
            .sortedBy { it.start }
        MetricData.Sleep(metric, withRespiratoryRate(client, sessions))
    }

    /**
     * Adds the respiratory rate during each sleep session. Without permission for it the sessions
     * stay without respiratory rate; the sleep is still shown.
     */
    private suspend fun withRespiratoryRate(
        client: HealthConnectClient,
        sessions: List<SleepInterval>,
    ): List<SleepInterval> {
        if (sessions.isEmpty()) return sessions
        val points = try {
            readAll(
                client, RespiratoryRateRecord::class,
                TimeRangeFilter.between(sessions.minOf { it.start }, sessions.maxOf { it.end }),
            ).map { DataPoint(it.time, it.rate) }
        } catch (_: SecurityException) {
            return sessions
        }
        return sessions.map { session ->
            session.copy(respiratoryRate = SleepAnalysis.pointsWithin(points, session.start, session.end))
        }
    }

    /**
     * Workouts of the day plus totals of the week and the month. A workout is assigned to the day
     * on which it starts. Week and month are read in one go; Health Connect also returns sessions
     * that merely overlap the range, and the assignment filters them out. The week starts on the
     * first weekday of the configured locale (as in the calendar).
     */
    val exercise = MetricReader { client, metric, day ->
        val (weekStart, weekEnd) = ExerciseAnalysis.weekOf(day.date, WeekFields.of(Locale.getDefault()).firstDayOfWeek)
        val month = YearMonth.from(day.date)
        val from = minOf(weekStart, month.atDay(1))
        val to = maxOf(weekEnd, month.atEndOfMonth())
        val filter = TimeRangeFilter.between(
            from.atStartOfDay(day.zone).toInstant(),
            to.plusDays(1).atStartOfDay(day.zone).toInstant(),
        )
        val all = readAll(client, ExerciseSessionRecord::class, filter)
            .map {
                ExerciseInterval(
                    start = it.startTime,
                    end = it.endTime,
                    exerciseType = it.exerciseType,
                    title = it.title?.takeIf(String::isNotBlank),
                    sourcePackage = it.metadata.dataOrigin.packageName,
                    id = it.metadata.id,
                )
            }
            .distinct()
        MetricData.Exercise(
            metric,
            sessions = all.filter { it.start in day }.sortedBy { it.start },
            week = ExerciseAnalysis.summarize(all, weekStart, weekEnd, day.zone),
            month = ExerciseAnalysis.summarize(all, month.atDay(1), month.atEndOfMonth(), day.zone),
        )
    }

    /**
     * Days with data via an aggregate grouped by day: a single, cheap query per month,
     * regardless of how many measurements there are.
     */
    fun presenceByAggregate(aggregate: AggregateMetric<*>) = PresenceReader { client, month, _ ->
        val start = month.atDay(1).atStartOfDay()
        val end = month.plusMonths(1).atDay(1).atStartOfDay()
        client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(setOf(aggregate), TimeRangeFilter.between(start, end), Period.ofDays(1))
        )
            .filter { it.result.contains(aggregate) }
            .map { it.startTime.toLocalDate() }
            .toSet()
    }

    /**
     * Days with data by reading the records, for data types without a suitable aggregate or with
     * their own day assignment (sleep). [lookBehind] extends the read range backwards.
     */
    fun <T : Record> presenceByRecords(
        type: KClass<T>,
        lookBehind: Duration = Duration.ZERO,
        time: (T) -> Instant,
    ) = PresenceReader { client, month, zone ->
        val start = month.atDay(1).atStartOfDay(zone).toInstant()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant()
        readAll(client, type, TimeRangeFilter.between(start.minus(lookBehind), end))
            .map(time)
            .filter { !it.isBefore(start) && it.isBefore(end) }
            .map { it.atZone(zone).toLocalDate() }
            .toSet()
    }
}

/** Pure logic for filling in the hourly values (testable without Health Connect). */
object HourlyBuckets {

    /**
     * Creates one value for each full hour from the start of the day; hours without data get 0.
     * For today the series ends at [until]. Each point lies in the middle of its hour so that
     * the chart assigns the value to the right period.
     */
    fun fill(day: DayRange, buckets: List<DataPoint>, until: Instant): List<DataPoint> {
        val hours = day.duration.toHours().toInt()
        val byIndex = buckets.groupBy { Duration.between(day.start, it.time).toHours().toInt() }
            .mapValues { (_, points) -> points.sumOf { it.value } }
        val last = if (until.isBefore(day.end)) Duration.between(day.start, until).toHours().toInt() else hours - 1
        if (last < 0) return emptyList()
        return (0..minOf(last, hours - 1)).map { index ->
            val mid = day.start.plus(Duration.ofHours(index.toLong())).plus(Duration.ofMinutes(30))
            DataPoint(mid, byIndex[index] ?: 0.0)
        }
    }
}
