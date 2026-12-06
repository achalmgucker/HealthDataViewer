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

/** Liest die Daten eines Datentyps für einen Tag aus Health Connect. */
fun interface MetricReader {
    suspend fun read(client: HealthConnectClient, metric: HealthMetric, day: DayRange): MetricData
}

/** Ermittelt, an welchen Tagen eines Monats Daten eines Datentyps vorliegen (für den Kalender). */
fun interface PresenceReader {
    suspend fun daysWithData(client: HealthConnectClient, month: YearMonth, zone: ZoneId): Set<LocalDate>
}

/** Wiederverwendbare Lesefunktionen für die verschiedenen Arten von Health-Connect-Daten. */
internal object MetricReaders {

    /** Liest alle Records eines Typs im Zeitraum, inklusive aller Ergebnisseiten. */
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

    /** Records mit genau einem Zeitpunkt und einem Wert (Gewicht, Ruhepuls, SpO₂ …). */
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

    /** Herzfrequenz: Jeder Record enthält eine Reihe von Samples, die einzeln dargestellt werden. */
    val heartRate = MetricReader { client, metric, day ->
        MetricData.Samples(metric, listOf(Series(heartRateSamples(client, day.start, day.end))))
    }

    /** Alle Pulswerte im Zeitraum [start, end), zeitlich sortiert. */
    suspend fun heartRateSamples(client: HealthConnectClient, start: Instant, end: Instant): List<DataPoint> =
        readAll(client, HeartRateRecord::class, TimeRangeFilter.between(start, end))
            .flatMap { it.samples }
            .filter { !it.time.isBefore(start) && it.time.isBefore(end) }
            .map { DataPoint(it.time, it.beatsPerMinute.toDouble()) }
            .distinct()
            .sortedBy { it.time }

    /** Blutdruck: zwei Reihen (systolisch, diastolisch) mit gemeinsamen Zeitpunkten. */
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
     * Über Zeiträume summierte Werte: Die Tagessumme kommt aus [HealthConnectClient.aggregate]
     * (Health Connect entfernt dabei Duplikate mehrerer Quellen), der Verlauf aus stündlich
     * gruppierten Aggregaten.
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
     * Schlaf wird dem Tag zugeordnet, an dem die Sitzung endet (die Nacht auf diesen Tag).
     * Deshalb wird ab dem Vortag gelesen.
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
            // Dieselbe Sitzung aus mehreren Quellen nur einmal zeigen, bevorzugt mit Phasen.
            .sortedByDescending { it.stages.size }
            .distinctBy { it.start to it.end }
            .sortedBy { it.start }
        MetricData.Sleep(metric, withRespiratoryRate(client, sessions))
    }

    /**
     * Ergänzt die Schlafsitzungen um die Atemfrequenz während der Sitzung. Fehlt die Berechtigung
     * dafür, bleiben die Sitzungen ohne Atemfrequenz; der Schlaf wird trotzdem angezeigt.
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
     * Trainings des Tages sowie Summen der Woche und des Monats. Ein Training wird dem Tag
     * zugeordnet, an dem es beginnt. Gelesen wird einmal für Woche und Monat zusammen; Health
     * Connect liefert dabei auch Sitzungen, die nur hineinragen, die Zuordnung filtert sie aus.
     * Die Woche beginnt am Wochentag der eingestellten Sprache (wie im Kalender).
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
     * Tage mit Daten über ein tageweise gruppiertes Aggregat: eine einzige, günstige Abfrage
     * pro Monat, unabhängig davon, wie viele Messwerte vorliegen.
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
     * Tage mit Daten durch Lesen der Records, für Datentypen ohne passendes Aggregat oder
     * mit eigener Tageszuordnung (Schlaf). [lookBehind] erweitert den Lesezeitraum nach vorne.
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

/** Reine Logik zum Auffüllen der Stundenwerte (testbar ohne Health Connect). */
object HourlyBuckets {

    /**
     * Erzeugt für jede volle Stunde ab Tagesbeginn einen Wert; Stunden ohne Daten bekommen 0.
     * Für den heutigen Tag endet die Reihe bei [until]. Die Punkte liegen jeweils in der
     * Mitte der Stunde, damit das Diagramm den Wert dem richtigen Zeitraum zuordnet.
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
