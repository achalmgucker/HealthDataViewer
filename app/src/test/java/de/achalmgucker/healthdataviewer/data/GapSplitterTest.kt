package de.achalmgucker.healthdataviewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant

class GapSplitterTest {

    private val t0 = Instant.parse("2026-11-15T00:00:00Z")

    private fun at(minutes: Long, value: Double = 60.0) = DataPoint(t0.plus(Duration.ofMinutes(minutes)), value)

    @Test
    fun empty_givesNoSegments() {
        assertTrue(GapSplitter.split(emptyList()).isEmpty())
    }

    @Test
    fun denseSeries_staysOneSegment() {
        val points = (0L..30L).map { at(it * 2) }
        assertEquals(listOf(points), GapSplitter.split(points))
    }

    @Test
    fun longGap_splitsIntoTwoSegments() {
        // Wie die Testdaten auf dem Gerät: Gruppe um 2 Uhr und Gruppe um 12 Uhr.
        val night = (0L..10L).map { at(105 + it * 3) }
        val noon = (0L..18L).map { at(705 + it * 4) }
        val segments = GapSplitter.split(night + noon)
        assertEquals(2, segments.size)
        assertEquals(night, segments[0])
        assertEquals(noon, segments[1])
    }

    @Test
    fun gapEqualToLimit_isNotSplit() {
        // Stündliche Werte (Schritte usw.) dürfen nicht zerfallen.
        val hourly = (0L..23L).map { at(it * 60 + 30) }
        assertEquals(1, GapSplitter.split(hourly).size)
    }

    @Test
    fun isolatedPoint_becomesOwnSegment() {
        val segments = GapSplitter.split(listOf(at(0), at(10), at(300), at(600), at(605)))
        assertEquals(listOf(2, 1, 2), segments.map { it.size })
    }
}
