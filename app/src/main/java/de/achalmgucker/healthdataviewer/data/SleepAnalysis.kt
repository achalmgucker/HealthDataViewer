package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.SleepSessionRecord
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Ebene einer Schlafphase im Hypnogramm, von oben (wach) nach unten (Tiefschlaf) geordnet.
 * [SLEEPING] steht für Schlaf ohne genauere Phase (manche Quellen unterscheiden nur wach/schlafend).
 */
enum class SleepLevel { AWAKE, REM, LIGHT, SLEEPING, DEEP }

/** Eine Schlafphase innerhalb einer Schlafsitzung. */
data class SleepStage(val start: Instant, val end: Instant, val level: SleepLevel) {
    val duration: Duration get() = Duration.between(start, end)
}

object SleepAnalysis {

    /**
     * Ordnet eine `SleepSessionRecord.STAGE_TYPE_*`-Konstante einer Ebene zu. „Wach im Bett“ und
     * „Nicht im Bett“ zählen als wach; unbekannte Phasen liefern `null` (sie bleiben eine Lücke).
     */
    fun levelOf(stageType: Int): SleepLevel? = when (stageType) {
        SleepSessionRecord.STAGE_TYPE_AWAKE,
        SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED,
        SleepSessionRecord.STAGE_TYPE_OUT_OF_BED -> SleepLevel.AWAKE
        SleepSessionRecord.STAGE_TYPE_REM -> SleepLevel.REM
        SleepSessionRecord.STAGE_TYPE_LIGHT -> SleepLevel.LIGHT
        SleepSessionRecord.STAGE_TYPE_SLEEPING -> SleepLevel.SLEEPING
        SleepSessionRecord.STAGE_TYPE_DEEP -> SleepLevel.DEEP
        else -> null
    }

    /** Beschneidet die Phasen auf die Sitzung [start] … [end], verwirft leere und sortiert sie. */
    fun clip(stages: List<SleepStage>, start: Instant, end: Instant): List<SleepStage> =
        stages.mapNotNull { s ->
            val from = maxOf(s.start, start)
            val to = minOf(s.end, end)
            if (from < to) SleepStage(from, to, s.level) else null
        }.sortedBy { it.start }

    /** Dauer je Ebene, in der Reihenfolge von [SleepLevel]; Ebenen ohne Anteil fehlen. */
    fun durationsByLevel(stages: List<SleepStage>): Map<SleepLevel, Duration> =
        SleepLevel.entries.mapNotNull { level ->
            val total = stages.filter { it.level == level }
                .fold(Duration.ZERO) { acc, s -> acc + s.duration }
            if (total.isZero) null else level to total
        }.toMap()

    /**
     * Ganzzahlige Prozentanteile der [durations], die zusammen genau 100 ergeben: Jeder Anteil wird
     * abgerundet, die restlichen Prozentpunkte erhalten die Einträge mit den größten Nachkommaresten
     * (Hare-Niemeyer). Bei einer Gesamtdauer von null sind alle Anteile 0.
     */
    fun <K> percentages(durations: Map<K, Duration>): Map<K, Int> {
        val total = durations.values.sumOf { it.toMillis() }
        if (total <= 0L) return durations.mapValues { 0 }
        val exact = durations.mapValues { (_, d) -> d.toMillis() * 100.0 / total }
        val result = exact.mapValues { (_, v) -> v.toInt() }.toMutableMap()
        val missing = 100 - result.values.sum()
        exact.entries.sortedByDescending { (_, v) -> v - v.toInt() }
            .take(missing)
            .forEach { (key, _) -> result[key] = result.getValue(key) + 1 }
        return durations.keys.associateWith { result.getValue(it) }
    }

    /** Die Punkte im Zeitraum [start] … [end] (jeweils inklusive), ohne Duplikate und zeitlich sortiert. */
    fun pointsWithin(points: List<DataPoint>, start: Instant, end: Instant): List<DataPoint> =
        points.filter { !it.time.isBefore(start) && !it.time.isAfter(end) }
            .distinct()
            .sortedBy { it.time }

    /**
     * Volle Stunden zwischen [start] und [end] (jeweils inklusive) als Achsenbeschriftung; der
     * Abstand wird so gewählt, dass es höchstens [maxTicks] Marken sind.
     */
    fun hourTicks(start: Instant, end: Instant, zone: ZoneId, maxTicks: Int = 6): List<Instant> {
        if (!start.isBefore(end)) return emptyList()
        var first = start.atZone(zone).truncatedTo(ChronoUnit.HOURS)
        if (first.toInstant().isBefore(start)) first = first.plusHours(1)
        val all = generateSequence(first) { it.plusHours(1) }
            .takeWhile { !it.toInstant().isAfter(end) }
            .toList()
        if (all.isEmpty()) return emptyList()
        val step = (all.size + maxTicks - 1) / maxTicks
        return all.filter { it.hour % step == 0 }.ifEmpty { all.take(1) }.map { it.toInstant() }
    }
}
