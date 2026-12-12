package de.achalmgucker.healthdataviewer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.health.connect.client.records.ExerciseSessionRecord
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.data.DataPoint
import de.achalmgucker.healthdataviewer.data.ExerciseAnalysis
import de.achalmgucker.healthdataviewer.data.ExerciseDetails
import de.achalmgucker.healthdataviewer.data.ExerciseInterval
import de.achalmgucker.healthdataviewer.data.ExerciseLapInfo
import de.achalmgucker.healthdataviewer.data.ExerciseSegmentInfo
import de.achalmgucker.healthdataviewer.data.ExerciseTypes
import de.achalmgucker.healthdataviewer.data.GapSplitter
import de.achalmgucker.healthdataviewer.data.Stats
import de.achalmgucker.healthdataviewer.ui.ExerciseDetailState
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme
import de.achalmgucker.healthdataviewer.util.AppLabels
import de.achalmgucker.healthdataviewer.ui.currentLocale
import de.achalmgucker.healthdataviewer.util.Formatters
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Colors of heart rate zones 1–5 (from easy to maximum). */
private val ZONE_COLORS = listOf(
    Color(0xFF90A4AE), Color(0xFF42A5F5), Color(0xFF66BB6A), Color(0xFFFFA726), Color(0xFFEF5350),
)

/** Full-screen detail view of a workout. */
@Composable
fun ExerciseDetailDialog(
    state: ExerciseDetailState,
    maxHeartRate: Int?,
    onSetMaxHeartRate: (Int?) -> Unit,
    onRequestRoute: () -> Unit,
    onDismiss: () -> Unit,
    zone: ZoneId = ZoneId.systemDefault(),
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(Modifier.fillMaxSize()) {
            ExerciseDetailContent(state, maxHeartRate, onSetMaxHeartRate, onRequestRoute, onDismiss, zone)
        }
    }
}

@Composable
private fun ExerciseDetailContent(
    state: ExerciseDetailState,
    maxHeartRate: Int?,
    onSetMaxHeartRate: (Int?) -> Unit,
    onRequestRoute: () -> Unit,
    onDismiss: () -> Unit,
    zone: ZoneId,
) {
    val session = state.session
    Column(Modifier.safeDrawingPadding()) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
            IconButton(onClick = onDismiss) {
                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.close))
            }
            Text(
                exerciseName(session),
                style = MaterialTheme.typography.titleLarge,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val date = session.start.atZone(zone).toLocalDate()
            Text(
                stringResource(
                    R.string.exercise_when,
                    Formatters.dateWithWeekday(date, currentLocale()),
                    Formatters.time(session.start, zone, currentLocale()),
                    Formatters.timeOnDay(session.end, date, zone, currentLocale()),
                ),
                style = MaterialTheme.typography.bodyLarge,
            )
            Text(
                stringResource(
                    R.string.exercise_source,
                    AppLabels.label(LocalContext.current.packageManager, session.sourcePackage),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            when {
                state.isLoading -> Box(Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                state.error != null -> Text(
                    stringResource(R.string.exercise_detail_error, state.error),
                    color = MaterialTheme.colorScheme.error,
                )
                state.details != null -> {
                    DetailSections(state.details, maxHeartRate, onSetMaxHeartRate)
                    RouteSection(session, state.details.route, state.routeConsentDenied, onRequestRoute)
                    MissingPermissionsNote(state.details)
                }
            }
        }
    }
}

@Composable
private fun DetailSections(details: ExerciseDetails, maxHeartRate: Int?, onSetMaxHeartRate: (Int?) -> Unit) {
    var editMaxHeartRate by rememberSaveable { mutableStateOf(false) }

    SectionCard(stringResource(R.string.exercise_summary)) {
        SummaryRows(details)
    }

    SectionCard(stringResource(R.string.exercise_heart_rate_course)) {
        if (details.heartRate.size >= 2) {
            SessionChart(
                details.heartRate, details.session, MaterialTheme.colorScheme.primary,
                stringResource(R.string.exercise_heart_rate_course),
            )
            Text(
                stringResource(R.string.exercise_minutes_since_start),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            Text(stringResource(R.string.exercise_no_heart_rate), style = MaterialTheme.typography.bodyMedium)
        }
    }

    if (details.heartRate.isNotEmpty()) {
        SectionCard(stringResource(R.string.exercise_zones)) {
            if (maxHeartRate == null) {
                Text(stringResource(R.string.zones_need_max_hr), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton(onClick = { editMaxHeartRate = true }) { Text(stringResource(R.string.zones_enter_max_hr)) }
            } else {
                HeartRateZones(details, maxHeartRate)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.zones_based_on, maxHeartRate),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { editMaxHeartRate = true }) { Text(stringResource(R.string.change)) }
                }
            }
        }
    }

    if (details.segments.isNotEmpty()) {
        SectionCard(stringResource(R.string.exercise_segments)) { SegmentList(details) }
    }
    if (details.laps.isNotEmpty()) {
        SectionCard(stringResource(R.string.exercise_laps)) { LapList(details) }
    }

    if (editMaxHeartRate) {
        MaxHeartRateDialog(
            current = maxHeartRate,
            onDismiss = { editMaxHeartRate = false },
            onConfirm = {
                onSetMaxHeartRate(it)
                editMaxHeartRate = false
            },
        )
    }
}

/** Time span of a segment or lap relative to the workout start, its duration and average heart rate. */
@Composable
private fun partTimeText(details: ExerciseDetails, start: Instant, end: Instant): String {
    val sessionStart = details.session.start
    val from = Formatters.minutesSeconds(Duration.between(sessionStart, start).coerceAtLeast(Duration.ZERO))
    val to = Formatters.minutesSeconds(Duration.between(sessionStart, end).coerceAtLeast(Duration.ZERO))
    val duration = Formatters.minutesSeconds(Duration.between(start, end).coerceAtLeast(Duration.ZERO))
    val heartRate = ExerciseAnalysis.averageHeartRate(details.heartRate, start, end)
    return if (heartRate == null) {
        stringResource(R.string.exercise_part_time, from, to, duration)
    } else {
        stringResource(R.string.exercise_part_time_hr, from, to, duration, Formatters.number(heartRate, 0, currentLocale()))
    }
}

@Composable
private fun PartTimesHint() {
    Text(
        stringResource(R.string.exercise_times_since_start),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Up to this many segments are listed individually right away, otherwise only on request. */
private const val SEGMENTS_SHOWN_EXPANDED = 8

/**
 * Segments of a workout: timeline over the workout duration, summary per type and the individual
 * segments. OHealth, for example, splits walking into many activity and pause segments; the
 * individual list is then collapsed initially.
 */
@Composable
private fun SegmentList(details: ExerciseDetails) {
    val segments = details.segments
    val summary = remember(segments) { ExerciseAnalysis.segmentSummary(segments) }
    val colors = segmentColors(summary.map { it.type })
    val count = pluralStringResource(R.plurals.exercise_segment_count, segments.size, segments.size)
    val reps = ExerciseAnalysis.totalRepetitions(segments)
    Text(
        if (reps > 0) {
            stringResource(
                R.string.exercise_segment_count_with_reps, count,
                pluralStringResource(R.plurals.exercise_repetitions, reps, reps),
            )
        } else {
            count
        },
        style = MaterialTheme.typography.bodyMedium,
    )
    SegmentTimeline(details, colors)
    summary.forEach { item ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            LegendDot(colors.getValue(item.type))
            Spacer(Modifier.width(8.dp))
            Text(segmentName(item.type), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(
                if (item.repetitions > 0) {
                    stringResource(
                        R.string.exercise_segment_type_summary_reps, item.count, compactDuration(item.total),
                        pluralStringResource(R.plurals.exercise_reps_short, item.repetitions, item.repetitions),
                    )
                } else {
                    stringResource(R.string.exercise_segment_type_summary, item.count, compactDuration(item.total))
                },
                style = MaterialTheme.typography.bodyMedium,
            )
        }
    }

    var expanded by rememberSaveable { mutableStateOf(segments.size <= SEGMENTS_SHOWN_EXPANDED) }
    if (expanded) {
        HorizontalDivider(Modifier.padding(vertical = 4.dp))
        segments.forEachIndexed { index, segment -> SegmentRow(index + 1, segment, details) }
        PartTimesHint()
    }
    if (segments.size > SEGMENTS_SHOWN_EXPANDED) {
        TextButton(onClick = { expanded = !expanded }) {
            Text(
                if (expanded) stringResource(R.string.exercise_segments_show_less)
                else stringResource(R.string.exercise_segments_show_all, segments.size)
            )
        }
    }
}

/** Name of a segment type; unknown types as "Segment (type n)". */
@Composable
private fun segmentName(type: Int): String =
    ExerciseTypes.segmentLabelRes(type)?.let { stringResource(it) } ?: stringResource(R.string.segment_unknown, type)

/** Color per segment type: pauses grey, activity types from a fixed palette in the order of [types]. */
@Composable
private fun segmentColors(types: List<Int>): Map<Int, Color> {
    val palette = listOf(
        MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.tertiary,
        Color(0xFF66BB6A), Color(0xFFFFA726), Color(0xFFAB47BC), Color(0xFF26A69A),
    )
    val resting = MaterialTheme.colorScheme.outline
    var next = 0
    return types.associateWith { type ->
        if (ExerciseTypes.isRestingSegment(type)) resting else palette[next++ % palette.size]
    }
}

/** Duration below one hour as "12:05 min", otherwise as "1 h 5 min". */
@Composable
private fun compactDuration(duration: Duration): String =
    if (duration < Duration.ofHours(1)) {
        stringResource(R.string.duration_min_sec, Formatters.minutesSeconds(duration))
    } else {
        durationText(duration)
    }

/** Timeline over the entire workout duration; each segment in the color of its type. */
@Composable
private fun SegmentTimeline(details: ExerciseDetails, colors: Map<Int, Color>) {
    val session = details.session
    val total = session.duration.toMillis().toFloat().coerceAtLeast(1f)
    val track = MaterialTheme.colorScheme.surfaceVariant
    val description = stringResource(R.string.exercise_segments_timeline)
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(16.dp)
            .semantics { contentDescription = description },
    ) {
        val radius = CornerRadius(4.dp.toPx())
        drawRoundRect(track, cornerRadius = radius)
        details.segments.forEach { segment ->
            val from = (Duration.between(session.start, segment.start).toMillis() / total).coerceIn(0f, 1f)
            val to = (Duration.between(session.start, segment.end).toMillis() / total).coerceIn(0f, 1f)
            if (to > from) {
                drawRect(
                    colors.getValue(segment.type),
                    topLeft = Offset(from * size.width, 0f),
                    size = Size(maxOf((to - from) * size.width, 1f), size.height),
                )
            }
        }
    }
}

@Composable
private fun SegmentRow(number: Int, segment: ExerciseSegmentInfo, details: ExerciseDetails) {
    val resting = ExerciseTypes.isRestingSegment(segment.type)
    val titleColor = if (resting) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
    val repetitions = ExerciseAnalysis.repetitionsOf(segment)
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(
                stringResource(R.string.exercise_segment_title, number, segmentName(segment.type)),
                style = MaterialTheme.typography.titleSmall,
                color = titleColor,
            )
            Text(
                partTimeText(details, segment.start, segment.end),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (repetitions > 0) {
            Text(pluralStringResource(R.plurals.exercise_reps_short, repetitions, repetitions), style = MaterialTheme.typography.bodyLarge)
        }
    }
}

/** Laps of a workout with length, pace or speed and average heart rate. */
@Composable
private fun LapList(details: ExerciseDetails) {
    // One unit for all laps so that "1.00 km" and "998 m" do not alternate.
    val inKm = details.laps.any { (it.lengthMeters ?: 0.0) >= 1000.0 }
    details.laps.forEachIndexed { index, lap -> LapRow(index + 1, lap, details, inKm) }
    PartTimesHint()
}

@Composable
private fun LapRow(number: Int, lap: ExerciseLapInfo, details: ExerciseDetails, inKm: Boolean) {
    val meters = lap.lengthMeters?.takeIf { it > 0 }
    val title = if (meters == null) {
        stringResource(R.string.exercise_lap_title, number)
    } else {
        stringResource(R.string.exercise_lap_title_length, number, lengthText(meters, inKm))
    }
    val km = meters?.div(1000.0)
    val tempo = km?.let {
        if (ExerciseAnalysis.usesPace(details.session.exerciseType)) {
            ExerciseAnalysis.pacePerKm(it, lap.duration)
                ?.let { pace -> stringResource(R.string.pace_value, Formatters.minutesSeconds(pace)) }
        } else {
            ExerciseAnalysis.speedKmh(it, lap.duration)
                ?.let { speed -> stringResource(R.string.speed_value, Formatters.number(speed, 1, currentLocale())) }
        }
    }
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                partTimeText(details, lap.start, lap.end),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (tempo != null) Text(tempo, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Length in kilometers ("1.25 km") or meters ("400 m"). */
@Composable
private fun lengthText(meters: Double, inKm: Boolean): String =
    if (inKm) {
        stringResource(R.string.length_km, Formatters.number(meters / 1000.0, 2, currentLocale()))
    } else {
        stringResource(R.string.length_m, Formatters.number(meters, 0, currentLocale()))
    }

@Composable
private fun MissingPermissionsNote(details: ExerciseDetails) {
    if (details.missingMetrics.isEmpty()) return
    Text(
        stringResource(
            R.string.missing_permissions_text,
            details.missingMetrics.sortedBy { it.ordinal }.map { stringResource(it.labelRes) }.joinToString(", "),
        ),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun SectionCard(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            content()
        }
    }
}

@Composable
private fun SummaryRows(details: ExerciseDetails) {
    val duration = details.session.duration
    StatRow(stringResource(R.string.exercise_duration), durationText(duration))

    details.distanceKm?.takeIf { it >= 0.01 }?.let { km ->
        StatRow(stringResource(R.string.metric_distance), stringResource(R.string.length_km, Formatters.number(km, 2, currentLocale())))
        if (ExerciseAnalysis.usesPace(details.session.exerciseType)) {
            ExerciseAnalysis.pacePerKm(km, duration)?.let {
                StatRow(stringResource(R.string.exercise_pace), stringResource(R.string.pace_value, Formatters.minutesSeconds(it)))
            }
        } else {
            ExerciseAnalysis.speedKmh(km, duration)?.let {
                StatRow(stringResource(R.string.exercise_speed), stringResource(R.string.speed_value, Formatters.number(it, 1, currentLocale())))
            }
        }
    }
    details.activeKcal?.takeIf { it > 0 }?.let {
        StatRow(stringResource(R.string.metric_active_calories), stringResource(R.string.energy_kcal, Formatters.number(it, 0, currentLocale())))
    }
    details.steps?.takeIf { it > 0 }?.let {
        StatRow(stringResource(R.string.metric_steps), Formatters.number(it.toDouble(), 0, currentLocale()))
    }
    Stats.of(details.heartRate.map { it.value })?.let { stats ->
        StatRow(
            stringResource(R.string.metric_heart_rate),
            stringResource(R.string.exercise_hr_value, Formatters.number(stats.average, 0, currentLocale()), Formatters.number(stats.max, 0, currentLocale())),
        )
    }
}

@Composable
internal fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Course of measurements during a workout; x-axis in minutes since start. */
@Composable
internal fun SessionChart(points: List<DataPoint>, session: ExerciseInterval, color: Color, description: String) {
    val total = session.duration.toMillis().toDouble().coerceAtLeast(1.0)
    fun fraction(time: Instant) = (Duration.between(session.start, time).toMillis() / total).coerceIn(0.0, 1.0).toFloat()
    LineChart(
        series = listOf(
            ChartSeries(
                segments = GapSplitter.split(points, ExerciseAnalysis.MAX_SAMPLE_GAP)
                    .map { segment -> segment.map { fraction(it.time) to it.value } },
                color = color,
            )
        ),
        xLabels = ExerciseAnalysis.axisMinutes(session.duration).map { minute ->
            XLabel(fraction(session.start.plus(Duration.ofMinutes(minute))), "$minute")
        },
        contentDescription = description,
    )
}

@Composable
private fun HeartRateZones(details: ExerciseDetails, maxHeartRate: Int) {
    val times = remember(details, maxHeartRate) {
        ExerciseAnalysis.timeInZones(details.heartRate, maxHeartRate, details.session.end)
    }
    val longest = times.maxOf { it.seconds }.coerceAtLeast(1)
    (5 downTo 1).forEach { zone ->
        val range = ExerciseAnalysis.zoneRange(zone, maxHeartRate)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(Modifier.fillMaxWidth()) {
                Text(
                    stringResource(R.string.zone_label, zone, range.first, range.last),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(durationText(times[zone]), style = MaterialTheme.typography.bodyMedium)
            }
            ZoneBar(times[zone].seconds.toFloat() / longest, ZONE_COLORS[zone - 1])
        }
    }
    if (!times[0].isZero) {
        Row(Modifier.fillMaxWidth()) {
            Text(
                stringResource(R.string.zone_below, ExerciseAnalysis.zoneRange(1, maxHeartRate).first),
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.weight(1f),
            )
            Text(durationText(times[0]), style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun ZoneBar(fraction: Float, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(8.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(4.dp))
    ) {
        if (fraction > 0f) {
            Box(
                Modifier
                    .fillMaxWidth(fraction.coerceIn(0.02f, 1f))
                    .height(8.dp)
                    .background(color, RoundedCornerShape(4.dp))
            )
        }
    }
}

/** Input of the maximum heart rate; "Remove" deletes the stored value. */
@Composable
private fun MaxHeartRateDialog(current: Int?, onDismiss: () -> Unit, onConfirm: (Int?) -> Unit) {
    var text by rememberSaveable { mutableStateOf(current?.toString().orEmpty()) }
    val value = text.toIntOrNull()
    val valid = value != null && value in ExerciseAnalysis.MAX_HEART_RATE_RANGE
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.max_hr_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.max_hr_text), style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = text,
                    onValueChange = { new -> text = new.filter(Char::isDigit).take(3) },
                    label = { Text(stringResource(R.string.max_hr_label)) },
                    singleLine = true,
                    isError = text.isNotEmpty() && !valid,
                    supportingText = {
                        val range = ExerciseAnalysis.MAX_HEART_RATE_RANGE
                        Text(stringResource(R.string.max_hr_range, range.first, range.last))
                    },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(value) }, enabled = valid) { Text(stringResource(R.string.ok)) }
        },
        dismissButton = {
            Row {
                if (current != null) {
                    TextButton(onClick = { onConfirm(null) }) { Text(stringResource(R.string.remove)) }
                    Spacer(Modifier.width(4.dp))
                }
                TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
            }
        },
    )
}

// ---------- Previews with sample data ----------

@Preview(showBackground = true, widthDp = 380, heightDp = 1100)
@Composable
private fun ExerciseDetailPreview() {
    val start = Instant.parse("2026-12-05T06:12:00Z")
    val session = ExerciseInterval(
        start, start.plus(Duration.ofMinutes(46)),
        ExerciseSessionRecord.EXERCISE_TYPE_RUNNING, title = null, sourcePackage = "com.example.watch",
    )
    val heartRate = (0 until 46 * 6).map { i ->
        DataPoint(start.plusSeconds(i * 10L), 105.0 + 55.0 * kotlin.math.sin(i / 90.0) + (i % 7))
    }
    HealthDataViewerTheme(darkTheme = false) {
        Surface {
            ExerciseDetailContent(
                ExerciseDetailState(
                    session, isLoading = false,
                    details = ExerciseDetails(
                        session, heartRate, 7.3, 512.0, 6840, missingMetrics = emptySet(),
                        // Laps of 1 km each, the last one shorter.
                        laps = (0 until 8).map { i ->
                            val lapStart = start.plusSeconds(i * 378L)
                            val last = i == 7
                            ExerciseLapInfo(
                                lapStart,
                                if (last) start.plus(Duration.ofMinutes(46)) else lapStart.plusSeconds(378),
                                if (last) 300.0 else 1000.0,
                            )
                        },
                    ),
                ),
                maxHeartRate = 185, onSetMaxHeartRate = {}, onRequestRoute = {}, onDismiss = {}, zone = ZoneId.of("Europe/Berlin"),
            )
        }
    }
}

@Preview(showBackground = true, widthDp = 380, heightDp = 1400)
@Composable
private fun StrengthDetailPreview() {
    val start = Instant.parse("2026-12-05T17:42:00Z")
    val session = ExerciseInterval(
        start, start.plus(Duration.ofMinutes(14)),
        ExerciseSessionRecord.EXERCISE_TYPE_STRENGTH_TRAINING, title = null, sourcePackage = "com.example.watch",
    )
    // Alternating a set (45 s) and a rest (60 s).
    val plan = listOf(
        androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS to 12,
        androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_BENCH_PRESS to 10,
        androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_SQUAT to 15,
        androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_LAT_PULL_DOWN to 12,
    )
    val segments = plan.flatMapIndexed { i, (type, reps) ->
        val setStart = start.plusSeconds(i * 105L)
        listOf(
            ExerciseSegmentInfo(setStart, setStart.plusSeconds(45), type, reps),
            ExerciseSegmentInfo(
                setStart.plusSeconds(45), setStart.plusSeconds(105),
                androidx.health.connect.client.records.ExerciseSegment.EXERCISE_SEGMENT_TYPE_REST, 0,
            ),
        )
    }
    val heartRate = (0 until 14 * 12).map { i ->
        DataPoint(start.plusSeconds(i * 5L), 100.0 + 25.0 * kotlin.math.sin(i / 10.0))
    }
    HealthDataViewerTheme(darkTheme = false) {
        Surface {
            ExerciseDetailContent(
                ExerciseDetailState(
                    session, isLoading = false,
                    details = ExerciseDetails(
                        session, heartRate, null, 95.0, null, missingMetrics = emptySet(), segments = segments,
                    ),
                ),
                maxHeartRate = 185, onSetMaxHeartRate = {}, onRequestRoute = {}, onDismiss = {}, zone = ZoneId.of("Europe/Berlin"),
            )
        }
    }
}
