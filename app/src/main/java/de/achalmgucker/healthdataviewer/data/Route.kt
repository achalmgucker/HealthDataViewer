package de.achalmgucker.healthdataviewer.data

import androidx.health.connect.client.records.ExerciseRoute
import java.time.Instant
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A point of a GPS route; [altitude] in meters if the source provides it. */
data class RoutePoint(
    val time: Instant,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
)

/** Whether and how the GPS route of a workout is available. */
sealed interface RouteState {
    /** The route is available. */
    data class Data(val points: List<RoutePoint>) : RouteState

    /** Health Connect only releases the route after the user consents. */
    data object ConsentRequired : RouteState

    /** There is no route for this workout. */
    data object NoData : RouteState
}

/** Converts a Health Connect route into [RoutePoint]s sorted by time. */
fun ExerciseRoute.toRoutePoints(): List<RoutePoint> =
    route.map { RoutePoint(it.time, it.latitude, it.longitude, it.altitude?.inMeters) }.sortedBy { it.time }

/** Pure geometry for drawing routes (testable without Android). */
object RouteGeometry {

    private const val EARTH_RADIUS_M = 6_371_000.0

    /** Distance between two points in meters (haversine formula). */
    fun distanceMeters(a: RoutePoint, b: RoutePoint): Double {
        val lat1 = Math.toRadians(a.latitude)
        val lat2 = Math.toRadians(b.latitude)
        val dLat = lat2 - lat1
        val dLon = Math.toRadians(b.longitude - a.longitude)
        val h = sin(dLat / 2).pow(2) + cos(lat1) * cos(lat2) * sin(dLon / 2).pow(2)
        return 2 * EARTH_RADIUS_M * asin(sqrt(h.coerceIn(0.0, 1.0)))
    }

    /** Length of the route in meters. */
    fun totalDistanceMeters(points: List<RoutePoint>): Double =
        points.zipWithNext().sumOf { (a, b) -> distanceMeters(a, b) }

    /**
     * Projects the points into a planar coordinate system in meters (x to the east, y to the
     * north) around the center of the route. For routes of a few kilometers the error is
     * negligible.
     */
    fun project(points: List<RoutePoint>): List<Pair<Double, Double>> {
        if (points.isEmpty()) return emptyList()
        val lat0 = (points.minOf { it.latitude } + points.maxOf { it.latitude }) / 2
        val lon0 = (points.minOf { it.longitude } + points.maxOf { it.longitude }) / 2
        val k = cos(Math.toRadians(lat0))
        return points.map {
            Math.toRadians(it.longitude - lon0) * EARTH_RADIUS_M * k to
                Math.toRadians(it.latitude - lat0) * EARTH_RADIUS_M
        }
    }

    /** Largest "round" length (1, 2 or 5 × 10ⁿ meters) that is at most [maxMeters] long. */
    fun niceScaleLength(maxMeters: Double): Double {
        if (maxMeters < 1.0) return 0.0
        val power = 10.0.pow(floor(log10(maxMeters)))
        return listOf(5.0, 2.0, 1.0).map { it * power }.first { it <= maxMeters }
    }

    /**
     * Total ascent in meters. Fluctuations below [threshold] are ignored so that GPS noise does
     * not inflate the value.
     */
    fun ascentMeters(altitudes: List<Double>, threshold: Double = 3.0): Double {
        if (altitudes.isEmpty()) return 0.0
        var reference = altitudes.first()
        var gain = 0.0
        altitudes.drop(1).forEach { altitude ->
            when {
                altitude - reference >= threshold -> {
                    gain += altitude - reference
                    reference = altitude
                }
                reference - altitude >= threshold -> reference = altitude
            }
        }
        return gain
    }
}

/** Creates GPX 1.1 files readable by map apps such as OsmAnd, Komoot or Google Earth. */
object GpxWriter {

    fun write(name: String, points: List<RoutePoint>): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n")
        append("<gpx version=\"1.1\" creator=\"HealthDataViewer\" xmlns=\"http://www.topografix.com/GPX/1/1\">\n")
        append("  <trk>\n")
        append("    <name>").append(escape(name)).append("</name>\n")
        append("    <trkseg>\n")
        points.forEach { p ->
            append("      <trkpt lat=\"").append(coordinate(p.latitude))
                .append("\" lon=\"").append(coordinate(p.longitude)).append("\">")
            p.altitude?.let { append("<ele>").append(String.format(Locale.ROOT, "%.1f", it)).append("</ele>") }
            append("<time>").append(p.time).append("</time></trkpt>\n")
        }
        append("    </trkseg>\n")
        append("  </trk>\n")
        append("</gpx>\n")
    }

    private fun coordinate(value: Double) = String.format(Locale.ROOT, "%.7f", value)

    private fun escape(text: String) = text
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")
}
