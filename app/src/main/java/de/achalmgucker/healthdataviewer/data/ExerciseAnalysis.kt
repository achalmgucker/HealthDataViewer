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
 * Ein Abschnitt eines Trainings, z. B. ein Satz Bankdrücken oder eine Pause.
 *
 * @property type `ExerciseSegment.EXERCISE_SEGMENT_TYPE_*`-Konstante.
 * @property repetitions Anzahl der Wiederholungen; 0, wenn die Quell-App keine angibt.
 */
data class ExerciseSegmentInfo(
    val start: Instant,
    val end: Instant,
    val type: Int,
    val repetitions: Int,
) {
    val duration: Duration get() = Duration.between(start, end)
}

/** Abschnitte einer Art innerhalb eines Trainings, siehe [ExerciseAnalysis.segmentSummary]. */
data class SegmentTypeSummary(val type: Int, val count: Int, val total: Duration, val repetitions: Int)

/** Eine Runde eines Trainings; [lengthMeters] ist `null`, wenn die Quell-App keine Länge angibt. */
data class ExerciseLapInfo(
    val start: Instant,
    val end: Instant,
    val lengthMeters: Double?,
) {
    val duration: Duration get() = Duration.between(start, end)
}

/** Die für die Detailansicht eines Trainings gelesenen Daten. */
data class ExerciseDetails(
    val session: ExerciseInterval,
    /** Pulswerte während des Trainings, zeitlich sortiert. */
    val heartRate: List<DataPoint>,
    val distanceKm: Double?,
    val activeKcal: Double?,
    val steps: Long?,
    /** Datentypen, die mangels Berechtigung nicht gelesen werden konnten. */
    val missingMetrics: Set<HealthMetric>,
    val route: RouteState = RouteState.NoData,
    /** Abschnitte (Übungen, Pausen) in zeitlicher Reihenfolge; leer, wenn die Quell-App keine liefert. */
    val segments: List<ExerciseSegmentInfo> = emptyList(),
    /** Runden in zeitlicher Reihenfolge; leer, wenn die Quell-App keine liefert. */
    val laps: List<ExerciseLapInfo> = emptyList(),
)

/** Reine Auswertungslogik für Trainings (testbar ohne Health Connect). */
object ExerciseAnalysis {

    /** Untergrenzen der Pulszonen 1–5 als Anteil des Maximalpulses (5-Zonen-Modell). */
    val ZONE_LOWER_BOUNDS = listOf(0.5, 0.6, 0.7, 0.8, 0.9)

    /** Längere Abstände zwischen zwei Pulswerten gelten als Messlücke und zählen zu keiner Zone. */
    val MAX_SAMPLE_GAP: Duration = Duration.ofMinutes(2)

    /** Gültiger Bereich für einen eingegebenen Maximalpuls. */
    val MAX_HEART_RATE_RANGE = 100..230

    /** Pulszone eines Werts: 0 = unterhalb von Zone 1, sonst 1–5. */
    fun zoneOf(bpm: Double, maxHeartRate: Int): Int = ZONE_LOWER_BOUNDS.count { bpm >= it * maxHeartRate }

    /** Pulsbereich der Zone [zone] (1–5) in bpm, jeweils inklusive. */
    fun zoneRange(zone: Int, maxHeartRate: Int): IntRange {
        require(zone in 1..5)
        val lower = (ZONE_LOWER_BOUNDS[zone - 1] * maxHeartRate).roundToInt()
        val upper = if (zone == 5) maxHeartRate else (ZONE_LOWER_BOUNDS[zone] * maxHeartRate).roundToInt() - 1
        return lower..upper
    }

    /**
     * Zeit in den Pulszonen; Index 0 = unterhalb von Zone 1, Index 1–5 = Zone 1–5.
     *
     * Jeder Pulswert gilt bis zum nächsten Wert (der letzte bis [end]). Abstände über [maxGap]
     * werden als Messlücke nicht gezählt.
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

    /** Tempo als Zeit pro Kilometer; `null` bei (fast) keiner Distanz. */
    fun pacePerKm(distanceKm: Double, duration: Duration): Duration? =
        if (distanceKm < 0.05) null else Duration.ofSeconds((duration.seconds / distanceKm).roundToLong())

    /** Durchschnittsgeschwindigkeit in km/h; `null` bei (fast) keiner Distanz oder Dauer. */
    fun speedKmh(distanceKm: Double, duration: Duration): Double? =
        if (distanceKm < 0.05 || duration.seconds <= 0) null else distanceKm / (duration.seconds / 3600.0)

    private val PACE_TYPES = setOf(
        E.EXERCISE_TYPE_RUNNING,
        E.EXERCISE_TYPE_RUNNING_TREADMILL,
        E.EXERCISE_TYPE_WALKING,
        E.EXERCISE_TYPE_HIKING,
    )

    /** Ob für diese Sportart das Tempo (min/km) statt der Geschwindigkeit (km/h) üblich ist. */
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
     * Ob bei dieser Sportart üblicherweise eine GPS-Strecke aufgezeichnet wird. Fehlt sie, zeigt
     * die Detailansicht einen Hinweis, statt den Bereich „Strecke“ stillschweigend wegzulassen.
     */
    fun expectsRoute(exerciseType: Int): Boolean = exerciseType in OUTDOOR_TYPES

    /** Erster und letzter Tag der Woche, in der [date] liegt. */
    fun weekOf(date: LocalDate, firstDayOfWeek: DayOfWeek): Pair<LocalDate, LocalDate> {
        val start = date.with(TemporalAdjusters.previousOrSame(firstDayOfWeek))
        return start to start.plusDays(6)
    }

    /**
     * Anzahl und Gesamtdauer der Trainings, die zwischen [from] und [to] (inklusive) beginnen.
     * Wie in der Tagesansicht zählt ein Training zu dem Tag, an dem es beginnt.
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
     * Durchschnittspuls im Zeitraum [start] bis [end] (Beginn inklusive, Ende exklusiv) als
     * einfacher Mittelwert der Messwerte; `null` ohne Messwerte in diesem Zeitraum.
     */
    fun averageHeartRate(samples: List<DataPoint>, start: Instant, end: Instant): Double? =
        samples.filter { !it.time.isBefore(start) && it.time.isBefore(end) }
            .map { it.value }
            .takeIf { it.isNotEmpty() }
            ?.average()

    /** Wiederholungen eines Abschnitts; 0 bei Arten, für die sie keine Bedeutung haben (Gehen, Pause …). */
    fun repetitionsOf(segment: ExerciseSegmentInfo): Int =
        if (ExerciseTypes.hasRepetitions(segment.type)) segment.repetitions else 0

    /** Summe der (sinnvollen) Wiederholungen aller Abschnitte, siehe [repetitionsOf]. */
    fun totalRepetitions(segments: List<ExerciseSegmentInfo>): Int = segments.sumOf { repetitionsOf(it) }

    /**
     * Zusammenfassung der Abschnitte je Art: Anzahl, Gesamtdauer und Wiederholungen. Bewegung
     * zuerst (nach Gesamtdauer absteigend), Pausen und Erholung am Ende.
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
     * Beschriftung der x-Achse in Minuten seit Beginn: 0 und Vielfache einer runden
     * Schrittweite, höchstens [maxLabels] Werte.
     */
    fun axisMinutes(total: Duration, maxLabels: Int = 6): List<Long> {
        val minutes = total.toMinutes()
        val step = listOf(1L, 2, 5, 10, 15, 20, 30, 60, 90, 120, 180, 240, 360)
            .firstOrNull { minutes / it + 1 <= maxLabels }
            ?: (minutes / (maxLabels - 1) + 1)
        return (0L..minutes step step).toList()
    }
}
