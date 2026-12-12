package de.achalmgucker.healthdataviewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class DayRangeTest {

    private val berlin = ZoneId.of("Europe/Berlin")

    @Test
    fun normalDay_has24Hours_andLocalMidnightBounds() {
        val day = DayRange.of(LocalDate.of(2026, 11, 15), berlin)
        assertEquals(Instant.parse("2026-11-14T23:00:00Z"), day.start)
        assertEquals(Instant.parse("2026-11-15T23:00:00Z"), day.end)
        assertEquals(Duration.ofHours(24), day.duration)
    }

    @Test
    fun springForward_has23Hours() {
        val day = DayRange.of(LocalDate.of(2026, 3, 29), berlin)
        assertEquals(Duration.ofHours(23), day.duration)
        assertEquals(Instant.parse("2026-03-28T23:00:00Z"), day.start)
        assertEquals(Instant.parse("2026-03-29T22:00:00Z"), day.end)
    }

    @Test
    fun fallBack_has25Hours() {
        val day = DayRange.of(LocalDate.of(2026, 10, 25), berlin)
        assertEquals(Duration.ofHours(25), day.duration)
    }

    @Test
    fun contains_isStartInclusive_endExclusive() {
        val day = DayRange.of(LocalDate.of(2026, 11, 15), berlin)
        assertTrue(day.start in day)
        assertFalse(day.end in day)
        assertFalse(day.start.minusMillis(1) in day)
    }

    @Test
    fun fractionOf_mapsNoonToHalf_andClampsOutside() {
        val day = DayRange.of(LocalDate.of(2026, 11, 15), berlin)
        assertEquals(0.5f, day.fractionOf(day.instantAtLocalHour(12)), 1e-6f)
        assertEquals(0f, day.fractionOf(day.start.minusSeconds(3600)), 0f)
        assertEquals(1f, day.fractionOf(day.end.plusSeconds(3600)), 0f)
    }

    @Test
    fun instantAtLocalHour_respectsDstShift() {
        // On 2026-03-29 the hour 02:00–03:00 is skipped, so 12:00 is 11 h after midnight, not 12 h.
        val day = DayRange.of(LocalDate.of(2026, 3, 29), berlin)
        assertEquals(Duration.ofHours(11), Duration.between(day.start, day.instantAtLocalHour(12)))
        assertEquals(day.end, day.instantAtLocalHour(24))
    }
}
