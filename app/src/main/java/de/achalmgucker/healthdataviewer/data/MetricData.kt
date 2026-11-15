package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
import java.time.Duration
import java.time.Instant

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

/** Eine Schlafphase (Schlafsitzung) mit Beginn und Ende. */
data class SleepInterval(val start: Instant, val end: Instant) {
    val duration: Duration get() = Duration.between(start, end)
}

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
}

/** Ob für einen Datentyp tatsächlich Daten vorliegen. */
fun MetricData.hasData(): Boolean = when (this) {
    is MetricData.Samples -> series.any { it.points.isNotEmpty() }
    is MetricData.Cumulative -> total > 0.0
    is MetricData.Sleep -> sessions.isNotEmpty()
}
