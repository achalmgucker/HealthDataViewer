package de.achalmgucker.healthdataviewer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.data.DataPoint
import de.achalmgucker.healthdataviewer.data.DayRange
import de.achalmgucker.healthdataviewer.data.ExerciseInterval
import de.achalmgucker.healthdataviewer.data.ExerciseSummary
import de.achalmgucker.healthdataviewer.data.ExerciseTypes
import de.achalmgucker.healthdataviewer.data.GapSplitter
import de.achalmgucker.healthdataviewer.data.HealthMetric
import de.achalmgucker.healthdataviewer.data.MetricData
import de.achalmgucker.healthdataviewer.data.Series
import de.achalmgucker.healthdataviewer.data.SleepAnalysis
import de.achalmgucker.healthdataviewer.data.SleepInterval
import de.achalmgucker.healthdataviewer.data.SleepLevel
import de.achalmgucker.healthdataviewer.data.SleepStage
import de.achalmgucker.healthdataviewer.data.Stats
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme
import de.achalmgucker.healthdataviewer.util.AppLabels
import de.achalmgucker.healthdataviewer.ui.currentLocale
import de.achalmgucker.healthdataviewer.util.Formatters
import java.time.Duration
import java.time.LocalDate
import java.time.ZoneId

/** Card with the data of one data type for the selected day. */
@Composable
fun MetricCard(
    data: MetricData,
    day: DayRange,
    modifier: Modifier = Modifier,
    onExerciseClick: (ExerciseInterval) -> Unit = {},
) {
    Card(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(data.metric.labelRes), style = MaterialTheme.typography.titleMedium)
            when (data) {
                is MetricData.Samples -> SamplesContent(data, day)
                is MetricData.Cumulative -> CumulativeContent(data, day)
                is MetricData.Sleep -> SleepContent(data, day)
                is MetricData.Exercise -> ExerciseContent(data, day, onExerciseClick)
            }
        }
    }
}

/** Series colors: first series primary color, second series tertiary color. */
@Composable
private fun seriesColor(index: Int): Color =
    if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary

@Composable
private fun SamplesContent(data: MetricData.Samples, day: DayRange) {
    val metric = data.metric
    val unit = stringResource(metric.unitRes)
    val locale = currentLocale()
    fun fmt(v: Double) = Formatters.number(v, metric.decimals, locale)

    if (data.pointCount == 1) {
        // Exactly one measurement: text only.
        val time = Formatters.time(data.series.first().points.first().time, day.zone, locale)
        val text = if (data.series.size >= 2) {
            stringResource(
                R.string.bp_value_at_time,
                fmt(data.series[0].points.first().value), fmt(data.series[1].points.first().value), unit, time,
            )
        } else {
            stringResource(R.string.value_at_time, fmt(data.series.first().points.first().value), unit, time)
        }
        Text(text, style = MaterialTheme.typography.headlineSmall)
        return
    }

    // Several measurements: statistics + chart.
    Text(
        pluralStringResource(R.plurals.measurement_count, data.pointCount, data.pointCount),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    data.series.forEachIndexed { index, series ->
        val stats = Stats.of(series.points.map { it.value }) ?: return@forEachIndexed
        val line = if (series.nameRes != null) {
            stringResource(
                R.string.stat_line_named, stringResource(series.nameRes),
                fmt(stats.min), fmt(stats.average), fmt(stats.max), unit,
            )
        } else {
            stringResource(R.string.stat_line, fmt(stats.min), fmt(stats.average), fmt(stats.max), unit)
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (data.series.size > 1) {
                LegendDot(seriesColor(index))
                Spacer(Modifier.width(8.dp))
            }
            Text(line, style = MaterialTheme.typography.bodyLarge)
        }
    }
    DayChart(data.series, day, contentDescription = stringResource(metric.labelRes))
}

@Composable
private fun CumulativeContent(data: MetricData.Cumulative, day: DayRange) {
    val metric = data.metric
    val unit = stringResource(metric.unitRes)
    Text(
        stringResource(R.string.total_value, Formatters.number(data.total, metric.decimals, currentLocale()), unit),
        style = MaterialTheme.typography.headlineSmall,
    )
    if (data.activeHours >= 2) {
        Text(
            stringResource(R.string.hourly_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        DayChart(listOf(Series(data.hourly)), day, contentDescription = stringResource(metric.labelRes))
    }
}

@Composable
private fun SleepContent(data: MetricData.Sleep, day: DayRange) {
    val locale = currentLocale()
    Text(
        stringResource(R.string.sleep_total, durationText(data.total)),
        style = MaterialTheme.typography.headlineSmall,
    )
    data.sessions.forEach { session ->
        Text(
            stringResource(
                R.string.sleep_session,
                Formatters.timeOnDay(session.start, day.date, day.zone, locale),
                Formatters.timeOnDay(session.end, day.date, day.zone, locale),
                durationText(session.duration),
            ),
            style = MaterialTheme.typography.bodyLarge,
        )
        if (session.stages.isNotEmpty()) {
            Hypnogram(session, day.zone, Modifier.padding(top = 4.dp), minPlotStart = SLEEP_PLOT_START)
            SleepStageSummary(session)
        }
        SleepRespiratoryRate(session, day)
    }
}

/** Shared left edge of hypnogram and respiratory rate chart so that the time axes are aligned. */
private val SLEEP_PLOT_START = 48.dp

/** Respiratory rate of a sleep session: average and range, plus the course from two measurements on. */
@Composable
private fun SleepRespiratoryRate(session: SleepInterval, day: DayRange) {
    val stats = Stats.of(session.respiratoryRate.map { it.value }) ?: return
    val metric = HealthMetric.RESPIRATORY_RATE
    val locale = currentLocale()
    fun fmt(v: Double) = Formatters.number(v, metric.decimals, locale)
    val unit = stringResource(metric.unitRes)
    Text(
        if (stats.count == 1) {
            stringResource(R.string.sleep_respiratory_rate_single, fmt(stats.average), unit)
        } else {
            stringResource(R.string.sleep_respiratory_rate, fmt(stats.average), fmt(stats.min), fmt(stats.max), unit)
        },
        style = MaterialTheme.typography.bodyMedium,
        modifier = Modifier.padding(top = 4.dp),
    )
    if (stats.count < 2) return
    val totalMillis = session.duration.toMillis().toFloat()
    fun fraction(time: java.time.Instant) = Duration.between(session.start, time).toMillis() / totalMillis
    LineChart(
        series = listOf(
            ChartSeries(
                segments = GapSplitter.split(session.respiratoryRate)
                    .map { segment -> segment.map { fraction(it.time) to it.value } },
                color = MaterialTheme.colorScheme.secondary,
            )
        ),
        xLabels = SleepAnalysis.hourTicks(session.start, session.end, day.zone)
            .map { XLabel(fraction(it), it.atZone(day.zone).hour.toString()) },
        height = 120.dp,
        contentDescription = stringResource(R.string.sleep_respiratory_rate_chart),
        minPlotStart = SLEEP_PLOT_START,
    )
}

/** Duration and share per sleep level of a session, e.g. "● Deep  1 h 20 min (18 %)". */
@Composable
private fun SleepStageSummary(session: SleepInterval) {
    val durations = SleepAnalysis.durationsByLevel(session.stages)
    if (durations.isEmpty()) return
    val percentages = SleepAnalysis.percentages(durations)
    Column(Modifier.padding(bottom = 4.dp)) {
        durations.forEach { (level, duration) ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                LegendDot(sleepLevelColor(level))
                Spacer(Modifier.width(8.dp))
                Text(
                    stringResource(sleepLevelLabel(level)),
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    stringResource(
                        R.string.sleep_stage_share,
                        durationText(duration),
                        percentages.getValue(level),
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun ExerciseContent(data: MetricData.Exercise, day: DayRange, onClick: (ExerciseInterval) -> Unit) {
    val packageManager = LocalContext.current.packageManager
    val locale = currentLocale()
    if (data.sessions.isEmpty()) {
        Text(stringResource(R.string.exercise_none_today), style = MaterialTheme.typography.bodyLarge)
    } else {
        Text(
            stringResource(R.string.exercise_total, durationText(data.total)),
            style = MaterialTheme.typography.headlineSmall,
        )
    }
    data.sessions.forEach { session ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClickLabel = stringResource(R.string.exercise_show_details)) { onClick(session) }
                .padding(vertical = 4.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(exerciseName(session), style = MaterialTheme.typography.titleSmall)
                Text(
                    stringResource(
                        R.string.sleep_session,
                        Formatters.time(session.start, day.zone, locale),
                        Formatters.timeOnDay(session.end, day.date, day.zone, locale),
                        durationText(session.duration),
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    stringResource(R.string.exercise_source, AppLabels.label(packageManager, session.sourcePackage)),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    HorizontalDivider(Modifier.padding(vertical = 4.dp))
    SummaryLine(
        stringResource(R.string.exercise_week, Formatters.dayMonth(data.week.from, locale), Formatters.dayMonth(data.week.to, locale)),
        data.week,
    )
    SummaryLine(Formatters.monthYear(data.month.from, locale), data.month)
}

/** A row "period … workout time · count". */
@Composable
private fun SummaryLine(label: String, summary: ExerciseSummary) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Text(
            if (summary.count == 0) {
                stringResource(R.string.exercise_none)
            } else {
                stringResource(
                    R.string.exercise_summary_value,
                    durationText(summary.total),
                    pluralStringResource(R.plurals.exercise_count, summary.count, summary.count),
                )
            },
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/** Exercise type, followed by the title if there is one, e.g. "Running – Evening run". */
@Composable
internal fun exerciseName(session: ExerciseInterval): String {
    val type = ExerciseTypes.labelRes(session.exerciseType)?.let { stringResource(it) }
        ?: stringResource(R.string.exercise_unknown, session.exerciseType)
    return if (session.title != null && session.title != type) {
        stringResource(R.string.exercise_name_with_title, type, session.title)
    } else {
        type
    }
}

/** Duration as "1 h 5 min", or below one hour as "46 min". */
@Composable
internal fun durationText(duration: Duration): String {
    val (h, m) = Formatters.hoursAndMinutes(duration)
    return if (h == 0) stringResource(R.string.duration_m, m) else stringResource(R.string.duration_hm, h, m)
}

@Composable
private fun DayChart(series: List<Series>, day: DayRange, contentDescription: String) {
    LineChart(
        series = series.mapIndexed { index, s ->
            ChartSeries(
                segments = GapSplitter.split(s.points)
                    .map { segment -> segment.map { day.fractionOf(it.time) to it.value } },
                color = seriesColor(index),
            )
        },
        xLabels = defaultHourLabels { hour -> day.fractionOf(day.instantAtLocalHour(hour)) },
        contentDescription = contentDescription,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
internal fun LegendDot(color: Color) {
    Box(
        Modifier
            .size(10.dp)
            .background(color, CircleShape)
    )
}

// ---------- Previews with sample data ----------

private val previewDay = DayRange.of(LocalDate.of(2026, 11, 15), ZoneId.of("Europe/Berlin"))

private fun previewPoints(count: Int, base: Double, amplitude: Double): List<DataPoint> =
    (0 until count).map { i ->
        DataPoint(
            previewDay.start.plus(Duration.ofMinutes(30L + i * (1380L / count))),
            base + amplitude * kotlin.math.sin(i / 3.0),
        )
    }

/** Sample night: sequence of level and duration in minutes from [start]. */
private fun previewSleepStages(start: java.time.Instant): List<SleepStage> {
    val pattern = listOf(
        SleepLevel.AWAKE to 10, SleepLevel.LIGHT to 25, SleepLevel.DEEP to 50, SleepLevel.LIGHT to 30,
        SleepLevel.REM to 20, SleepLevel.LIGHT to 40, SleepLevel.DEEP to 35, SleepLevel.LIGHT to 30,
        SleepLevel.REM to 30, SleepLevel.AWAKE to 5, SleepLevel.LIGHT to 50, SleepLevel.REM to 35,
        SleepLevel.LIGHT to 45, SleepLevel.AWAKE to 10,
    )
    var t = start
    return pattern.map { (level, minutes) ->
        val end = t.plus(Duration.ofMinutes(minutes.toLong()))
        SleepStage(t, end, level).also { t = end }
    }
}

@Preview(showBackground = true, widthDp = 380)
@Composable
private fun HeartRateCardPreview() {
    HealthDataViewerTheme(darkTheme = false) {
        MetricCard(
            MetricData.Samples(HealthMetric.HEART_RATE, listOf(Series(previewPoints(40, 72.0, 14.0)))),
            previewDay,
        )
    }
}

@Preview(showBackground = true, widthDp = 380)
@Composable
private fun BloodPressureCardPreview() {
    HealthDataViewerTheme(darkTheme = true) {
        MetricCard(
            MetricData.Samples(
                HealthMetric.BLOOD_PRESSURE,
                listOf(
                    Series(previewPoints(4, 125.0, 8.0), R.string.series_systolic),
                    Series(previewPoints(4, 82.0, 5.0), R.string.series_diastolic),
                ),
            ),
            previewDay,
        )
    }
}

@Preview(showBackground = true, widthDp = 380)
@Composable
private fun SingleValueAndSleepPreview() {
    HealthDataViewerTheme(darkTheme = false) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            MetricCard(
                MetricData.Samples(HealthMetric.WEIGHT, listOf(Series(previewPoints(1, 78.4, 0.0)))),
                previewDay,
            )
            MetricCard(
                MetricData.Exercise(
                    HealthMetric.EXERCISE,
                    listOf(
                        ExerciseInterval(
                            previewDay.start.plus(Duration.ofHours(7).plusMinutes(12)),
                            previewDay.start.plus(Duration.ofHours(7).plusMinutes(58)),
                            androidx.health.connect.client.records.ExerciseSessionRecord.EXERCISE_TYPE_RUNNING,
                            title = null,
                            sourcePackage = "com.example.watch",
                        )
                    ),
                    week = ExerciseSummary(
                        LocalDate.of(2026, 11, 9), LocalDate.of(2026, 11, 15), 3, Duration.ofMinutes(142),
                    ),
                    month = ExerciseSummary(
                        LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30), 9, Duration.ofMinutes(431),
                    ),
                ),
                previewDay,
            )
            MetricCard(
                MetricData.Sleep(
                    HealthMetric.SLEEP,
                    listOf(
                        SleepInterval(
                            previewDay.start.minus(Duration.ofMinutes(55)),
                            previewDay.start.plus(Duration.ofHours(6).plusMinutes(40)),
                            previewSleepStages(previewDay.start.minus(Duration.ofMinutes(55))),
                            respiratoryRate = (0 until 40).map { i ->
                                DataPoint(
                                    previewDay.start.minus(Duration.ofMinutes(50)).plus(Duration.ofMinutes(i * 11L)),
                                    14.0 + 2 * kotlin.math.sin(i / 4.0),
                                )
                            },
                        )
                    ),
                ),
                previewDay,
            )
        }
    }
}
