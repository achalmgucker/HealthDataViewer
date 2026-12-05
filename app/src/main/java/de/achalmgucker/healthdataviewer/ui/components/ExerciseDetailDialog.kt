package de.achalmgucker.healthdataviewer.ui.components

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
import de.achalmgucker.healthdataviewer.data.GapSplitter
import de.achalmgucker.healthdataviewer.data.Stats
import de.achalmgucker.healthdataviewer.ui.ExerciseDetailState
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme
import de.achalmgucker.healthdataviewer.util.AppLabels
import de.achalmgucker.healthdataviewer.util.Formatters
import java.time.Duration
import java.time.Instant
import java.time.ZoneId

/** Farben der Pulszonen 1–5 (von ruhig bis maximal). */
private val ZONE_COLORS = listOf(
    Color(0xFF90A4AE), Color(0xFF42A5F5), Color(0xFF66BB6A), Color(0xFFFFA726), Color(0xFFEF5350),
)

/** Vollbild-Detailansicht eines Trainings. */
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
                    Formatters.dateWithWeekday(date),
                    Formatters.time(session.start, zone),
                    Formatters.timeOnDay(session.end, date, zone),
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
        StatRow(stringResource(R.string.metric_distance), "${Formatters.number(km, 2)} ${stringResource(R.string.unit_km)}")
        if (ExerciseAnalysis.usesPace(details.session.exerciseType)) {
            ExerciseAnalysis.pacePerKm(km, duration)?.let {
                StatRow(stringResource(R.string.exercise_pace), stringResource(R.string.pace_value, Formatters.minutesSeconds(it)))
            }
        } else {
            ExerciseAnalysis.speedKmh(km, duration)?.let {
                StatRow(stringResource(R.string.exercise_speed), stringResource(R.string.speed_value, Formatters.number(it, 1)))
            }
        }
    }
    details.activeKcal?.takeIf { it > 0 }?.let {
        StatRow(stringResource(R.string.metric_active_calories), "${Formatters.number(it, 0)} ${stringResource(R.string.unit_kcal)}")
    }
    details.steps?.takeIf { it > 0 }?.let {
        StatRow(stringResource(R.string.metric_steps), Formatters.number(it.toDouble(), 0))
    }
    Stats.of(details.heartRate.map { it.value })?.let { stats ->
        StatRow(
            stringResource(R.string.metric_heart_rate),
            stringResource(R.string.exercise_hr_value, Formatters.number(stats.average, 0), Formatters.number(stats.max, 0)),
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

/** Verlauf von Messwerten während eines Trainings; x-Achse in Minuten seit Beginn. */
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

/** Eingabe des Maximalpulses; „Entfernen“ löscht den gespeicherten Wert. */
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

// ---------- Preview mit Beispieldaten ----------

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
                    details = ExerciseDetails(session, heartRate, 7.3, 512.0, 6840, missingMetrics = emptySet()),
                ),
                maxHeartRate = 185, onSetMaxHeartRate = {}, onRequestRoute = {}, onDismiss = {}, zone = ZoneId.of("Europe/Berlin"),
            )
        }
    }
}
