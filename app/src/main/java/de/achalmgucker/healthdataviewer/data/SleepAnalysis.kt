package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.SleepSessionRecord
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.temporal.ChronoUnit

/**
 * Level of a sleep stage in the hypnogram, ordered from top (awake) to bottom (deep sleep).
 * [SLEEPING] means sleep without a more specific stage (some sources only distinguish awake/asleep).
 */
enum class SleepLevel { AWAKE, REM, LIGHT, SLEEPING, DEEP }

/** A sleep stage within a sleep session. */
data class SleepStage(val start: Instant, val end: Instant, val level: SleepLevel) {
    val duration: Duration get() = Duration.between(start, end)
}

object SleepAnalysis {

    /**
     * Maps a `SleepSessionRecord.STAGE_TYPE_*` constant to a level. "Awake in bed" and
     * "out of bed" count as awake; unknown stages return `null` (they remain a gap).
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

    /** Clips the stages to the session [start] … [end], drops empty ones and sorts them. */
    fun clip(stages: List<SleepStage>, start: Instant, end: Instant): List<SleepStage> =
        stages.mapNotNull { s ->
            val from = maxOf(s.start, start)
            val to = minOf(s.end, end)
            if (from < to) SleepStage(from, to, s.level) else null
        }.sortedBy { it.start }

    /** Duration per level, in the order of [SleepLevel]; levels without a share are omitted. */
    fun durationsByLevel(stages: List<SleepStage>): Map<SleepLevel, Duration> =
        SleepLevel.entries.mapNotNull { level ->
            val total = stages.filter { it.level == level }
                .fold(Duration.ZERO) { acc, s -> acc + s.duration }
            if (total.isZero) null else level to total
        }.toMap()

    /**
     * Integer percentages of the [durations] that add up to exactly 100: each share is rounded
     * down, and the remaining percentage points go to the entries with the largest fractional
     * remainders (largest remainder method). With a total duration of zero all shares are 0.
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

    /** The points in the range [start] … [end] (both inclusive), without duplicates and sorted by time. */
    fun pointsWithin(points: List<DataPoint>, start: Instant, end: Instant): List<DataPoint> =
        points.filter { !it.time.isBefore(start) && !it.time.isAfter(end) }
            .distinct()
            .sortedBy { it.time }

    /**
     * Full hours between [start] and [end] (both inclusive) as axis labels; the spacing is chosen
     * so that there are at most [maxTicks] ticks.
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
