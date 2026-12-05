package de.achalmgucker.healthdataviewer.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class RouteTest {

    private val t0 = Instant.parse("2026-12-05T07:00:00Z")
    private fun point(seconds: Long, lat: Double, lon: Double, alt: Double? = null) =
        RoutePoint(t0.plusSeconds(seconds), lat, lon, alt)

    @Test
    fun distance_oneDegreeLatitudeIsAbout111Km() {
        val d = RouteGeometry.distanceMeters(point(0, 48.0, 9.0), point(1, 49.0, 9.0))
        assertEquals(111_195.0, d, 50.0)
    }

    @Test
    fun totalDistance_sumsSegments() {
        // Zwei Abschnitte von je etwa 100 m nach Norden.
        val points = listOf(point(0, 47.10, 11.21), point(30, 47.1009, 11.21), point(60, 47.1018, 11.21))
        assertEquals(200.0, RouteGeometry.totalDistanceMeters(points), 1.0)
        assertEquals(0.0, RouteGeometry.totalDistanceMeters(points.take(1)), 0.0)
    }

    @Test
    fun project_keepsDistancesAndOrientation() {
        val points = listOf(point(0, 47.10, 11.21), point(60, 47.1018, 11.2127))
        val (a, b) = RouteGeometry.project(points)
        val projected = kotlin.math.hypot(b.first - a.first, b.second - a.second)
        assertEquals(RouteGeometry.distanceMeters(points[0], points[1]), projected, 0.5)
        assertTrue("Osten ist positives x", b.first > a.first)
        assertTrue("Norden ist positives y", b.second > a.second)
    }

    @Test
    fun niceScaleLength_roundsDown() {
        assertEquals(500.0, RouteGeometry.niceScaleLength(730.0), 0.0)
        assertEquals(200.0, RouteGeometry.niceScaleLength(499.0), 0.0)
        assertEquals(1000.0, RouteGeometry.niceScaleLength(1999.0), 0.0)
        assertEquals(5.0, RouteGeometry.niceScaleLength(5.0), 0.0)
        assertEquals(0.0, RouteGeometry.niceScaleLength(0.5), 0.0)
    }

    @Test
    fun ascent_ignoresNoiseBelowThreshold() {
        assertEquals(0.0, RouteGeometry.ascentMeters(listOf(300.0, 301.0, 300.0, 302.0, 300.5)), 0.0)
        assertEquals(20.0, RouteGeometry.ascentMeters(listOf(300.0, 305.0, 310.0, 320.0)), 0.0)
        // 10 m hoch, 10 m runter, 5 m hoch.
        assertEquals(15.0, RouteGeometry.ascentMeters(listOf(300.0, 310.0, 300.0, 305.0)), 0.0)
        assertEquals(0.0, RouteGeometry.ascentMeters(emptyList()), 0.0)
    }

    @Test
    fun gpx_containsPointsAndEscapesName() {
        val gpx = GpxWriter.write("Laufen <Abend> & mehr", listOf(point(0, 47.10, 11.21, 380.25), point(5, 47.1001, 11.2101)))
        assertTrue(gpx.startsWith("<?xml"))
        assertTrue(gpx.contains("<name>Laufen &lt;Abend&gt; &amp; mehr</name>"))
        assertTrue(gpx.contains("<trkpt lat=\"47.1000000\" lon=\"11.2100000\"><ele>380.3</ele><time>2026-12-05T07:00:00Z</time></trkpt>"))
        assertTrue(gpx.contains("<trkpt lat=\"47.1001000\" lon=\"11.2101000\"><time>2026-12-05T07:00:05Z</time></trkpt>"))
        assertTrue(gpx.trimEnd().endsWith("</gpx>"))
    }
}
