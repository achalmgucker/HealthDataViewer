package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.SleepSessionRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class SleepAnalysisTest {

    private val zone = ZoneId.of("Europe/Berlin")
    private fun at(day: Int, hour: Int, minute: Int = 0): Instant =
        ZonedDateTime.of(2026, 11, day, hour, minute, 0, 0, zone).toInstant()

    @Test
    fun levelOf_mapsAwakeVariantsAndIgnoresUnknown() {
        assertEquals(SleepLevel.AWAKE, SleepAnalysis.levelOf(SleepSessionRecord.STAGE_TYPE_AWAKE_IN_BED))
        assertEquals(SleepLevel.AWAKE, SleepAnalysis.levelOf(SleepSessionRecord.STAGE_TYPE_OUT_OF_BED))
        assertEquals(SleepLevel.DEEP, SleepAnalysis.levelOf(SleepSessionRecord.STAGE_TYPE_DEEP))
        assertNull(SleepAnalysis.levelOf(SleepSessionRecord.STAGE_TYPE_UNKNOWN))
    }

    @Test
    fun clip_trimsToSessionDropsOutsideAndSorts() {
        val stages = listOf(
            SleepStage(at(15, 1), at(15, 3), SleepLevel.DEEP),
            SleepStage(at(14, 22), at(15, 1), SleepLevel.LIGHT),
            SleepStage(at(15, 7), at(15, 8), SleepLevel.AWAKE),
        )
        val clipped = SleepAnalysis.clip(stages, at(14, 23), at(15, 6))
        assertEquals(
            listOf(
                SleepStage(at(14, 23), at(15, 1), SleepLevel.LIGHT),
                SleepStage(at(15, 1), at(15, 3), SleepLevel.DEEP),
            ),
            clipped,
        )
    }

    @Test
    fun durationsByLevel_sumsPerLevelInLevelOrder() {
        val stages = listOf(
            SleepStage(at(15, 0), at(15, 1), SleepLevel.LIGHT),
            SleepStage(at(15, 1), at(15, 2), SleepLevel.DEEP),
            SleepStage(at(15, 2), at(15, 2, 30), SleepLevel.LIGHT),
            SleepStage(at(15, 2, 30), at(15, 2, 40), SleepLevel.AWAKE),
        )
        val result = SleepAnalysis.durationsByLevel(stages)
        assertEquals(listOf(SleepLevel.AWAKE, SleepLevel.LIGHT, SleepLevel.DEEP), result.keys.toList())
        assertEquals(Duration.ofMinutes(90), result[SleepLevel.LIGHT])
        assertEquals(Duration.ofMinutes(10), result[SleepLevel.AWAKE])
    }

    @Test
    fun percentages_alwaysSumTo100() {
        // Rounded individually this would give 6 + 29 + 46 + 20 = 101 %.
        val durations = linkedMapOf(
            SleepLevel.AWAKE to Duration.ofMinutes(20),
            SleepLevel.REM to Duration.ofMinutes(100),
            SleepLevel.LIGHT to Duration.ofMinutes(160),
            SleepLevel.DEEP to Duration.ofMinutes(70),
        )
        val result = SleepAnalysis.percentages(durations)
        assertEquals(100, result.values.sum())
        assertEquals(listOf(6, 28, 46, 20), result.values.toList())
    }

    @Test
    fun percentages_equalThirds() {
        val third = Duration.ofMinutes(20)
        val result = SleepAnalysis.percentages(mapOf("a" to third, "b" to third, "c" to third))
        assertEquals(100, result.values.sum())
    }

    @Test
    fun percentages_zeroTotal() {
        assertEquals(mapOf("a" to 0), SleepAnalysis.percentages(mapOf("a" to Duration.ZERO)))
    }

    @Test
    fun pointsWithin_keepsSessionRangeInclusiveSortedAndDistinct() {
        val points = listOf(
            DataPoint(at(15, 6, 1), 15.0),
            DataPoint(at(15, 3), 14.0),
            DataPoint(at(14, 23), 13.0),
            DataPoint(at(14, 22, 59), 18.0),
            DataPoint(at(15, 3), 14.0),
            DataPoint(at(15, 6), 16.0),
        )
        assertEquals(
            listOf(DataPoint(at(14, 23), 13.0), DataPoint(at(15, 3), 14.0), DataPoint(at(15, 6), 16.0)),
            SleepAnalysis.pointsWithin(points, at(14, 23), at(15, 6)),
        )
    }

    @Test
    fun hourTicks_fullHoursWithinRange() {
        val ticks = SleepAnalysis.hourTicks(at(14, 23, 10), at(15, 2, 0), zone)
        assertEquals(listOf(at(15, 0), at(15, 1), at(15, 2)), ticks)
    }

    @Test
    fun hourTicks_thinsOutLongNights() {
        // 22:30 … 7:30 gives 9 full hours; with at most 6 ticks every second one (even hours).
        val ticks = SleepAnalysis.hourTicks(at(14, 22, 30), at(15, 7, 30), zone)
        assertEquals(listOf(at(15, 0), at(15, 2), at(15, 4), at(15, 6)), ticks)
    }

    @Test
    fun hourTicks_shortNapWithoutFullHour() {
        assertEquals(emptyList<Instant>(), SleepAnalysis.hourTicks(at(15, 13, 10), at(15, 13, 40), zone))
    }
}
