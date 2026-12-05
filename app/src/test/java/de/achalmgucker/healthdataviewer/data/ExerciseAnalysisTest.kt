package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.ExerciseSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class ExerciseAnalysisTest {

    private val t0 = Instant.parse("2026-12-05T07:00:00Z")
    private fun at(seconds: Long, bpm: Double) = DataPoint(t0.plusSeconds(seconds), bpm)

    @Test
    fun zoneOf_usesLowerBoundsInclusive() {
        // Maximalpuls 200: Zone 1 ab 100, Zone 2 ab 120, … Zone 5 ab 180.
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
        // Die 10 Minuten bis zum zweiten Wert sind eine Lücke; nur die letzte Minute zählt.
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
    fun axisMinutes_choosesRoundStep() {
        assertEquals(listOf(0L, 10, 20, 30, 40), ExerciseAnalysis.axisMinutes(Duration.ofMinutes(46)))
        assertEquals(listOf(0L, 1, 2, 3, 4), ExerciseAnalysis.axisMinutes(Duration.ofMinutes(4)))
        assertEquals(listOf(0L, 30, 60, 90, 120, 150), ExerciseAnalysis.axisMinutes(Duration.ofMinutes(170)))
        assertEquals(listOf(0L), ExerciseAnalysis.axisMinutes(Duration.ofSeconds(30)))
    }
}
