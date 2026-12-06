package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

/** Ein einzelner Messwert zu einem Zeitpunkt. */
data class DataPoint(val time: Instant, val value: Double)

/** Eine Messreihe; [nameRes] ist nur gesetzt, wenn ein Datentyp mehrere Reihen hat (z. B. Blutdruck). */
data class Series(
    val points: List<DataPoint>,
    @StringRes val nameRes: Int? = null,
)

/** Einfache Kennzahlen einer Messreihe. */
data class Stats(val min: Double, val max: Double, val average: Double, val count: Int) {
    companion object {
        /** Liefert `null` für eine leere Liste. */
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
 * Eine Schlafsitzung mit Beginn und Ende.
 *
 * @property stages Schlafphasen, auf die Sitzung beschnitten und sortiert; leer, wenn die
 *   schreibende App keine Phasen liefert.
 * @property respiratoryRate Atemfrequenz (Atemzüge pro Minute) während der Sitzung, zeitlich
 *   sortiert; leer ohne Messwerte oder ohne Berechtigung.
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
 * Eine Trainingseinheit.
 *
 * @property exerciseType Sportart als `ExerciseSessionRecord.EXERCISE_TYPE_*`-Konstante.
 * @property title Optionaler Titel, den die schreibende App vergeben hat.
 * @property sourcePackage Paketname der App, die das Training in Health Connect geschrieben hat.
 * @property id ID des Records in Health Connect (für Strecke und Zustimmungsdialog).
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

/** Trainingssumme eines Zeitraums von [from] bis [to] (Kalendertage, jeweils inklusive). */
data class ExerciseSummary(
    val from: LocalDate,
    val to: LocalDate,
    val count: Int,
    val total: Duration,
)

/** Die für einen Tag gelesenen Daten eines Datentyps. */
sealed interface MetricData {
    val metric: HealthMetric

    /** Einzelne Messwerte (Herzfrequenz, Gewicht, Blutdruck …). */
    data class Samples(
        override val metric: HealthMetric,
        val series: List<Series>,
    ) : MetricData {
        val pointCount: Int get() = series.maxOfOrNull { it.points.size } ?: 0
    }

    /** Über Zeiträume summierte Werte (Schritte, Distanz, Kalorien) mit Stundenwerten. */
    data class Cumulative(
        override val metric: HealthMetric,
        val total: Double,
        val hourly: List<DataPoint>,
    ) : MetricData {
        /** Anzahl der Stunden, in denen tatsächlich etwas erfasst wurde. */
        val activeHours: Int get() = hourly.count { it.value > 0.0 }
    }

    /** Schlafsitzungen, die an diesem Tag enden. */
    data class Sleep(
        override val metric: HealthMetric,
        val sessions: List<SleepInterval>,
    ) : MetricData {
        val total: Duration get() = sessions.fold(Duration.ZERO) { acc, s -> acc + s.duration }
    }

    /**
     * Trainingseinheiten, die an diesem Tag beginnen, sowie die Summen der Woche und des
     * Monats, in denen der Tag liegt.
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

/** Ob für einen Datentyp tatsächlich Daten vorliegen. */
fun MetricData.hasData(): Boolean = when (this) {
    is MetricData.Samples -> series.any { it.points.isNotEmpty() }
    is MetricData.Cumulative -> total > 0.0
    is MetricData.Sleep -> sessions.isNotEmpty()
    is MetricData.Exercise -> sessions.isNotEmpty() || week.count > 0 || month.count > 0
}
