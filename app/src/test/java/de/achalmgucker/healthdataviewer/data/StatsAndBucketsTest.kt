package de.achalmgucker.healthdataviewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

class StatsAndBucketsTest {

    @Test
    fun stats_computesMinMaxAverage() {
        val stats = Stats.of(listOf(60.0, 80.0, 70.0, 90.0))!!
        assertEquals(60.0, stats.min, 0.0)
        assertEquals(90.0, stats.max, 0.0)
        assertEquals(75.0, stats.average, 1e-9)
        assertEquals(4, stats.count)
    }

    @Test
    fun stats_singleValue() {
        val stats = Stats.of(listOf(42.0))!!
        assertEquals(42.0, stats.min, 0.0)
        assertEquals(42.0, stats.max, 0.0)
        assertEquals(42.0, stats.average, 0.0)
    }

    @Test
    fun stats_emptyIsNull() {
        assertNull(Stats.of(emptyList()))
    }

    private val day = DayRange.of(LocalDate.of(2026, 11, 15), ZoneId.of("Europe/Berlin"))

    @Test
    fun hourlyBuckets_fillsMissingHoursWithZero() {
        val buckets = listOf(
            DataPoint(day.start.plus(Duration.ofHours(8)), 500.0),
            DataPoint(day.start.plus(Duration.ofHours(10)), 1200.0),
        )
        val filled = HourlyBuckets.fill(day, buckets, until = day.end)
        assertEquals(24, filled.size)
        assertEquals(500.0, filled[8].value, 0.0)
        assertEquals(0.0, filled[9].value, 0.0)
        assertEquals(1200.0, filled[10].value, 0.0)
        // Punkte liegen in der Mitte der Stunde.
        assertEquals(day.start.plus(Duration.ofMinutes(8 * 60 + 30)), filled[8].time)
    }

    @Test
    fun hourlyBuckets_endsAtCurrentTimeForToday() {
        val now = day.start.plus(Duration.ofHours(13).plusMinutes(20))
        val filled = HourlyBuckets.fill(day, emptyList(), until = now)
        assertEquals(14, filled.size) // Stunden 0 … 13
        assertTrue(filled.all { it.value == 0.0 })
    }

    @Test
    fun hourlyBuckets_respects25HourDay() {
        val longDay = DayRange.of(LocalDate.of(2026, 10, 25), ZoneId.of("Europe/Berlin"))
        assertEquals(25, HourlyBuckets.fill(longDay, emptyList(), until = longDay.end).size)
    }

    @Test
    fun cumulative_activeHoursCountsOnlyNonZero() {
        val data = MetricData.Cumulative(
            HealthMetric.STEPS, 1700.0,
            HourlyBuckets.fill(day, listOf(DataPoint(day.start.plus(Duration.ofHours(8)), 1700.0)), day.end),
        )
        assertEquals(1, data.activeHours)
    }
}
