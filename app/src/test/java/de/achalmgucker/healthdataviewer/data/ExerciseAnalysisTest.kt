package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.ExerciseSegment
import androidx.health.connect.client.records.ExerciseSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class ExerciseAnalysisTest {

    private val t0 = Instant.parse("2026-12-05T07:00:00Z")
    private fun at(seconds: Long, bpm: Double) = DataPoint(t0.plusSeconds(seconds), bpm)

    @Test
    fun zoneOf_usesLowerBoundsInclusive() {
        // Maximum heart rate 200: zone 1 from 100, zone 2 from 120, … zone 5 from 180.
        assertEquals(0, ExerciseAnalysis.zoneOf(99.0, 200))
        assertEquals(1, ExerciseAnalysis.zoneOf(100.0, 200))
        assertEquals(2, ExerciseAnalysis.zoneOf(139.0, 200))
        assertEquals(4, ExerciseAnalysis.zoneOf(179.9, 200))
        assertEquals(5, ExerciseAnalysis.zoneOf(180.0, 200))
        assertEquals(5, ExerciseAnalysis.zoneOf(210.0, 200))
    }

    @Test
    fun zoneRange_isContiguous() {
        assertEquals(95..113, ExerciseAnalysis.zoneRange(1, 190))
        assertEquals(114..132, ExerciseAnalysis.zoneRange(2, 190))
        assertEquals(171..190, ExerciseAnalysis.zoneRange(5, 190))
        (1..4).forEach { z ->
            assertEquals(ExerciseAnalysis.zoneRange(z, 187).last + 1, ExerciseAnalysis.zoneRange(z + 1, 187).first)
        }
    }

    @Test
    fun timeInZones_eachSampleLastsUntilNext_andLastUntilEnd() {
        val samples = listOf(at(0, 110.0), at(60, 150.0), at(120, 185.0))
        val zones = ExerciseAnalysis.timeInZones(samples, maxHeartRate = 200, end = t0.plusSeconds(150))
        assertEquals(Duration.ofSeconds(60), zones[1])
        assertEquals(Duration.ofSeconds(60), zones[3])
        assertEquals(Duration.ofSeconds(30), zones[5])
        assertEquals(Duration.ZERO, zones[0])
    }

    @Test
    fun timeInZones_skipsGapsLongerThanMaxGap() {
        val samples = listOf(at(0, 110.0), at(600, 110.0))
        val zones = ExerciseAnalysis.timeInZones(samples, maxHeartRate = 200, end = t0.plusSeconds(660))
        // The 10 minutes up to the second value are a gap; only the last minute counts.
        assertEquals(Duration.ofSeconds(60), zones[1])
    }

    @Test
    fun pace_andSpeed() {
        val duration = Duration.ofMinutes(30)
        assertEquals(Duration.ofSeconds(360), ExerciseAnalysis.pacePerKm(5.0, duration))
        assertEquals(10.0, ExerciseAnalysis.speedKmh(5.0, duration)!!, 1e-9)
        assertNull(ExerciseAnalysis.pacePerKm(0.0, duration))
        assertNull(ExerciseAnalysis.speedKmh(5.0, Duration.ZERO))
    }

    @Test
    fun usesPace_onlyForFootSports() {
        assertTrue(ExerciseAnalysis.usesPace(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertFalse(ExerciseAnalysis.usesPace(ExerciseSessionRecord.EXERCISE_TYPE_BIKING))
        assertFalse(ExerciseAnalysis.usesPace(ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL))
    }

    @Test
    fun expectsRoute_onlyForOutdoorSports() {
        assertTrue(ExerciseAnalysis.expectsRoute(ExerciseSessionRecord.EXERCISE_TYPE_BIKING))
        assertTrue(ExerciseAnalysis.expectsRoute(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING))
        assertFalse(ExerciseAnalysis.expectsRoute(ExerciseSessionRecord.EXERCISE_TYPE_BIKING_STATIONARY))
        assertFalse(ExerciseAnalysis.expectsRoute(ExerciseSessionRecord.EXERCISE_TYPE_RUNNING_TREADMILL))
        assertFalse(ExerciseAnalysis.expectsRoute(ExerciseSessionRecord.EXERCISE_TYPE_ELLIPTICAL))
    }

    @Test
    fun axisMinutes_choosesRoundStep() {
        assertEquals(listOf(0L, 10, 20, 30, 40), ExerciseAnalysis.axisMinutes(Duration.ofMinutes(46)))
        assertEquals(listOf(0L, 1, 2, 3, 4), ExerciseAnalysis.axisMinutes(Duration.ofMinutes(4)))
        assertEquals(listOf(0L, 30, 60, 90, 120, 150), ExerciseAnalysis.axisMinutes(Duration.ofMinutes(170)))
        assertEquals(listOf(0L), ExerciseAnalysis.axisMinutes(Duration.ofSeconds(30)))
    }

    @Test
    fun weekOf_respectsFirstDayOfWeek() {
        val saturday = LocalDate.of(2026, 12, 5)
        assertEquals(
            LocalDate.of(2026, 11, 30) to LocalDate.of(2026, 12, 6),
            ExerciseAnalysis.weekOf(saturday, DayOfWeek.MONDAY),
        )
        assertEquals(
            LocalDate.of(2026, 11, 29) to LocalDate.of(2026, 12, 5),
            ExerciseAnalysis.weekOf(saturday, DayOfWeek.SUNDAY),
        )
        // The first day of the week itself starts the week.
        val monday = LocalDate.of(2026, 11, 30)
        assertEquals(monday, ExerciseAnalysis.weekOf(monday, DayOfWeek.MONDAY).first)
    }

    @Test
    fun summarize_countsSessionsByLocalStartDate() {
        val zone = ZoneId.of("Europe/Berlin")
        fun session(start: String, minutes: Long): ExerciseInterval {
            val begin = LocalDate.parse(start.substring(0, 10)).atTime(
                start.substring(11, 13).toInt(), start.substring(14, 16).toInt(),
            ).atZone(zone).toInstant()
            return ExerciseInterval(begin, begin.plus(Duration.ofMinutes(minutes)), 0, null, "app")
        }
        val sessions = listOf(
            session("2026-11-29 23:30", 60), // Sunday before the week, ends on Monday: does not count
            session("2026-11-30 00:10", 45), // Monday shortly after midnight (still Sunday in UTC)
            session("2026-12-03 18:00", 30),
            session("2026-12-06 23:50", 20), // Sunday, last day of the week
            session("2026-12-07 07:00", 40), // next week
        )
        val week = ExerciseAnalysis.summarize(sessions, LocalDate.of(2026, 11, 30), LocalDate.of(2026, 12, 6), zone)
        assertEquals(3, week.count)
        assertEquals(Duration.ofMinutes(95), week.total)

        val december = ExerciseAnalysis.summarize(sessions, LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), zone)
        assertEquals(3, december.count)
        assertEquals(Duration.ofMinutes(90), december.total)

        val empty = ExerciseAnalysis.summarize(emptyList(), LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), zone)
        assertEquals(0, empty.count)
        assertEquals(Duration.ZERO, empty.total)
    }

    @Test
    fun averageHeartRate_startInclusiveEndExclusive() {
        val samples = listOf(at(0, 100.0), at(30, 120.0), at(60, 140.0), at(90, 200.0))
        // 0 s and 30 s count; 60 s is the end and no longer counts.
        assertEquals(110.0, ExerciseAnalysis.averageHeartRate(samples, t0, t0.plusSeconds(60))!!, 1e-9)
        assertEquals(170.0, ExerciseAnalysis.averageHeartRate(samples, t0.plusSeconds(60), t0.plusSeconds(120))!!, 1e-9)
    }

    @Test
    fun averageHeartRate_nullWithoutSamplesInRange() {
        assertNull(ExerciseAnalysis.averageHeartRate(listOf(at(0, 100.0)), t0.plusSeconds(10), t0.plusSeconds(20)))
        assertNull(ExerciseAnalysis.averageHeartRate(emptyList(), t0, t0.plusSeconds(20)))
    }

    private fun segment(fromSec: Long, toSec: Long, type: Int, reps: Int = 0) =
        ExerciseSegmentInfo(t0.plusSeconds(fromSec), t0.plusSeconds(toSec), type, reps)

    @Test
    fun totalRepetitions_onlyCountsStrengthExercises() {
        val segments = listOf(
            segment(0, 40, ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS, 12),
            segment(40, 100, ExerciseSegment.EXERCISE_SEGMENT_TYPE_REST, 1),
            segment(100, 140, ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT, 10),
            // OHealth sets the repetitions for walking to 1 across the board.
            segment(140, 600, ExerciseSegment.EXERCISE_SEGMENT_TYPE_WALKING, 1),
        )
        assertEquals(22, ExerciseAnalysis.totalRepetitions(segments))
        assertEquals(0, ExerciseAnalysis.totalRepetitions(emptyList()))
    }

    @Test
    fun segmentSummary_groupsByTypeWithPausesLast() {
        val segments = listOf(
            segment(0, 300, ExerciseSegment.EXERCISE_SEGMENT_TYPE_WALKING, 1),
            segment(300, 330, ExerciseSegment.EXERCISE_SEGMENT_TYPE_PAUSE, 1),
            segment(330, 400, ExerciseSegment.EXERCISE_SEGMENT_TYPE_BIKING, 1),
            segment(400, 900, ExerciseSegment.EXERCISE_SEGMENT_TYPE_WALKING, 1),
            segment(900, 950, ExerciseSegment.EXERCISE_SEGMENT_TYPE_PAUSE, 1),
        )
        val summary = ExerciseAnalysis.segmentSummary(segments)
        assertEquals(
            listOf(
                SegmentTypeSummary(ExerciseSegment.EXERCISE_SEGMENT_TYPE_WALKING, 2, Duration.ofSeconds(800), 0),
                SegmentTypeSummary(ExerciseSegment.EXERCISE_SEGMENT_TYPE_BIKING, 1, Duration.ofSeconds(70), 0),
                SegmentTypeSummary(ExerciseSegment.EXERCISE_SEGMENT_TYPE_PAUSE, 2, Duration.ofSeconds(80), 0),
            ),
            summary,
        )
    }
}
