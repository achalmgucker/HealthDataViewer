package de.achalmgucker.healthdataviewer.ui.components

import android.content.Context
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.data.DataPoint
import de.achalmgucker.healthdataviewer.data.ExerciseAnalysis
import de.achalmgucker.healthdataviewer.data.ExerciseInterval
import de.achalmgucker.healthdataviewer.data.GpxWriter
import de.achalmgucker.healthdataviewer.data.RouteGeometry
import de.achalmgucker.healthdataviewer.data.RoutePoint
import de.achalmgucker.healthdataviewer.data.RouteState
import de.achalmgucker.healthdataviewer.util.AppLabels
import de.achalmgucker.healthdataviewer.ui.currentLocale
import de.achalmgucker.healthdataviewer.util.Formatters
import de.achalmgucker.healthdataviewer.util.RouteSharing
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private val START_COLOR = Color(0xFF43A047)
private val END_COLOR = Color(0xFFE53935)

/**
 * "Route" section of the detail view. Shown if a route is available, Health Connect requires
 * consent, or the route is missing for an outdoor exercise type.
 */
@Composable
fun RouteSection(
    session: ExerciseInterval,
    route: RouteState,
    consentDenied: Boolean,
    onRequestRoute: () -> Unit,
) {
    when (route) {
        RouteState.NoData -> if (ExerciseAnalysis.expectsRoute(session.exerciseType)) {
            SectionCard(stringResource(R.string.route_title)) {
                val source = AppLabels.label(LocalContext.current.packageManager, session.sourcePackage)
                Text(stringResource(R.string.route_not_provided, source), style = MaterialTheme.typography.bodyMedium)
            }
        }
        RouteState.ConsentRequired -> SectionCard(stringResource(R.string.route_title)) {
            Text(stringResource(R.string.route_consent_text), style = MaterialTheme.typography.bodyMedium)
            if (consentDenied) {
                Text(
                    stringResource(R.string.route_consent_denied),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
            Button(onClick = onRequestRoute) { Text(stringResource(R.string.route_show)) }
        }
        is RouteState.Data -> SectionCard(stringResource(R.string.route_title)) {
            RouteContent(session, route.points)
        }
    }
}

@Composable
private fun RouteContent(session: ExerciseInterval, points: List<RoutePoint>) {
    val distanceKm = remember(points) { RouteGeometry.totalDistanceMeters(points) / 1000 }
    val altitudes = remember(points) { points.mapNotNull { p -> p.altitude?.let { DataPoint(p.time, it) } } }
    val locale = currentLocale()

    RouteDrawing(points)
    StatRow(stringResource(R.string.route_gps_distance), stringResource(R.string.length_km, Formatters.number(distanceKm, 2, locale)))
    if (altitudes.size >= 2) {
        val ascent = remember(altitudes) { RouteGeometry.ascentMeters(altitudes.map { it.value }) }
        StatRow(stringResource(R.string.route_ascent), stringResource(R.string.meters_value, Formatters.number(ascent, 0, locale)))
        StatRow(
            stringResource(R.string.route_altitude_range),
            stringResource(
                R.string.altitude_range_value,
                Formatters.number(altitudes.minOf { it.value }, 0, locale),
                Formatters.number(altitudes.maxOf { it.value }, 0, locale),
            ),
        )
        Text(stringResource(R.string.route_elevation_profile), style = MaterialTheme.typography.titleSmall)
        SessionChart(altitudes, session, MaterialTheme.colorScheme.tertiary, stringResource(R.string.route_elevation_profile))
    }
    RouteExportButtons(session, points)
}

/** Draws the route without a map background, with start, finish, scale bar and north arrow. */
@Composable
private fun RouteDrawing(points: List<RoutePoint>) {
    val projected = remember(points) { RouteGeometry.project(points) }
    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val lineColor = MaterialTheme.colorScheme.primary
    val scaleColor = MaterialTheme.colorScheme.onSurfaceVariant
    val description = stringResource(R.string.route_drawing_description)
    val north = stringResource(R.string.route_north)
    // Resolved here because string resources cannot be read inside the draw scope.
    val kmPattern = stringResource(R.string.length_km)
    val mPattern = stringResource(R.string.length_m)
    val locale = currentLocale()

    Canvas(
        Modifier
            .fillMaxWidth()
            .height(260.dp)
            .semantics { contentDescription = description }
    ) {
        val pad = 16.dp.toPx()
        val scaleArea = 28.dp.toPx()
        val minX = projected.minOf { it.first }
        val maxX = projected.maxOf { it.first }
        val minY = projected.minOf { it.second }
        val maxY = projected.maxOf { it.second }
        val width = size.width - 2 * pad
        val height = size.height - 2 * pad - scaleArea
        // Same scale in both directions so that the shape of the route is preserved.
        val metersPerPx = maxOf((maxX - minX) / width, (maxY - minY) / height, 0.01)
        val offsetX = pad + (width - (maxX - minX) / metersPerPx).toFloat() / 2
        val offsetY = pad + (height - (maxY - minY) / metersPerPx).toFloat() / 2
        fun toOffset(p: Pair<Double, Double>) = Offset(
            offsetX + ((p.first - minX) / metersPerPx).toFloat(),
            // y upwards = north
            offsetY + ((maxY - p.second) / metersPerPx).toFloat(),
        )

        val path = Path()
        projected.forEachIndexed { i, p ->
            val o = toOffset(p)
            if (i == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
        }
        drawPath(path, lineColor, style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))

        val start = toOffset(projected.first())
        val end = toOffset(projected.last())
        val r = 6.dp.toPx()
        drawRect(END_COLOR, topLeft = Offset(end.x - r, end.y - r), size = Size(2 * r, 2 * r))
        drawCircle(START_COLOR, radius = r, center = start)

        // Scale bar at the bottom left.
        val scaleMeters = RouteGeometry.niceScaleLength(size.width / 3 * metersPerPx)
        if (scaleMeters > 0) {
            val barPx = (scaleMeters / metersPerPx).toFloat()
            val y = size.height - 8.dp.toPx()
            val tick = 4.dp.toPx()
            val stroke = 1.5.dp.toPx()
            drawLine(scaleColor, Offset(pad, y), Offset(pad + barPx, y), strokeWidth = stroke)
            drawLine(scaleColor, Offset(pad, y - tick), Offset(pad, y), strokeWidth = stroke)
            drawLine(scaleColor, Offset(pad + barPx, y - tick), Offset(pad + barPx, y), strokeWidth = stroke)
            val label = if (scaleMeters >= 1000) {
                kmPattern.format(locale, Formatters.number(scaleMeters / 1000, 0, locale))
            } else {
                mPattern.format(locale, Formatters.number(scaleMeters, 0, locale))
            }
            val layout = textMeasurer.measure(label, labelStyle)
            drawText(layout, topLeft = Offset(pad + barPx + 6.dp.toPx(), y - layout.size.height / 2f - tick / 2))
        }
        // North arrow at the top right.
        val northLayout = textMeasurer.measure(north, labelStyle)
        drawText(northLayout, topLeft = Offset(size.width - northLayout.size.width - 4.dp.toPx(), 0f))
    }
}

@Composable
private fun RouteExportButtons(session: ExerciseInterval, points: List<RoutePoint>) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val name = exerciseName(session)
    val openTitle = stringResource(R.string.route_open_in)
    val shareTitle = stringResource(R.string.route_share)
    val fileName = stringResource(
        R.string.route_file_name,
        FILE_TIME.format(session.start.atZone(ZoneId.systemDefault())),
    )

    fun export(action: (Context, Uri) -> Unit) {
        scope.launch {
            val uri = withContext(Dispatchers.IO) {
                RouteSharing.writeGpx(context, fileName, GpxWriter.write(name, points))
            }
            action(context, uri)
        }
    }

    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(onClick = { export { c, uri -> RouteSharing.open(c, uri, openTitle) } }) { Text(openTitle) }
        OutlinedButton(onClick = { export { c, uri -> RouteSharing.share(c, uri, shareTitle) } }) { Text(shareTitle) }
    }
}

/** Local start time in GPX file names, e.g. "Workout_2026-12-05_0712.gpx". */
private val FILE_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmm")
