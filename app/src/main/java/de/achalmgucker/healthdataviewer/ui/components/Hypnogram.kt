package de.achalmgucker.healthdataviewer.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.data.SleepAnalysis
import de.achalmgucker.healthdataviewer.data.SleepInterval
import de.achalmgucker.healthdataviewer.data.SleepLevel
import java.time.Duration
import java.time.ZoneId

/** Name einer Schlafebene. */
@StringRes
internal fun sleepLevelLabel(level: SleepLevel): Int = when (level) {
    SleepLevel.AWAKE -> R.string.sleep_stage_awake
    SleepLevel.REM -> R.string.sleep_stage_rem
    SleepLevel.LIGHT -> R.string.sleep_stage_light
    SleepLevel.SLEEPING -> R.string.sleep_stage_sleeping
    SleepLevel.DEEP -> R.string.sleep_stage_deep
}

/** Farbe einer Schlafebene: je tiefer der Schlaf, desto kräftiger die Primärfarbe. */
@Composable
internal fun sleepLevelColor(level: SleepLevel): Color = when (level) {
    SleepLevel.AWAKE -> Color(0xFFF2A65A)
    SleepLevel.REM -> MaterialTheme.colorScheme.tertiary
    SleepLevel.LIGHT, SleepLevel.SLEEPING -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    SleepLevel.DEEP -> MaterialTheme.colorScheme.primary
}

/** Zwei Phasen gelten als lückenlos aufeinanderfolgend, wenn dazwischen weniger als das liegt. */
private val CONNECT_GAP: Duration = Duration.ofMinutes(1)

/**
 * Hypnogramm einer Schlafsitzung: x-Achse = Uhrzeit von Beginn bis Ende der Sitzung, je Zeile
 * eine Schlafebene (oben wach, unten Tiefschlaf). Gezeigt werden nur die Ebenen, die vorkommen.
 */
@Composable
fun Hypnogram(
    session: SleepInterval,
    zone: ZoneId,
    modifier: Modifier = Modifier,
    minPlotStart: Dp = 0.dp,
) {
    val stages = session.stages
    if (stages.isEmpty()) return
    val levels = SleepLevel.entries.filter { level -> stages.any { it.level == level } }
    val levelNames = levels.map { stringResource(sleepLevelLabel(it)) }
    val levelColors = levels.map { sleepLevelColor(it) }
    val ticks = SleepAnalysis.hourTicks(session.start, session.end, zone)
    val tickTexts = ticks.map { it.atZone(zone).hour.toString() }

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val connectorColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
    val rowHeight = 26.dp
    val totalMillis = Duration.between(session.start, session.end).toMillis().toFloat()
    val description = stringResource(R.string.sleep_stages_chart)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(rowHeight * levels.size + 20.dp)
            .semantics { contentDescription = description },
    ) {
        val gap = 6.dp.toPx()
        val nameLayouts = levelNames.map { textMeasurer.measure(it, labelStyle) }
        val tickLayouts = tickTexts.map { textMeasurer.measure(it, labelStyle) }
        val tickHeight = tickLayouts.maxOfOrNull { it.size.height } ?: 0

        val left = maxOf(nameLayouts.maxOf { it.size.width } + gap, minPlotStart.toPx())
        val right = size.width - (tickLayouts.lastOrNull()?.size?.width ?: 0) / 2f
        val top = 0f
        val bottom = size.height - tickHeight - gap
        val rowPx = (bottom - top) / levels.size
        val barHeight = rowPx * 0.7f

        fun xPos(instant: java.time.Instant): Float =
            left + Duration.between(session.start, instant).toMillis() / totalMillis * (right - left)
        fun rowCenter(level: SleepLevel): Float = top + (levels.indexOf(level) + 0.5f) * rowPx

        // Zeilenbeschriftung und Trennlinien der Ebenen.
        nameLayouts.forEachIndexed { i, layout ->
            val center = top + (i + 0.5f) * rowPx
            drawText(layout, topLeft = Offset(0f, center - layout.size.height / 2f))
        }
        drawLine(gridColor, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())
        // Uhrzeiten an vollen Stunden.
        ticks.zip(tickLayouts).forEach { (instant, layout) ->
            val x = xPos(instant)
            drawLine(gridColor, Offset(x, top), Offset(x, bottom), strokeWidth = 1.dp.toPx())
            drawText(layout, topLeft = Offset(x - layout.size.width / 2f, bottom + gap))
        }

        // Verbindungslinien zwischen aufeinanderfolgenden Phasen (Treppenform).
        stages.zipWithNext().forEach { (a, b) ->
            if (a.level != b.level && Duration.between(a.end, b.start) < CONNECT_GAP) {
                val x = xPos(b.start)
                drawLine(
                    connectorColor,
                    Offset(x, rowCenter(a.level)), Offset(x, rowCenter(b.level)),
                    strokeWidth = 1.dp.toPx(),
                )
            }
        }
        // Balken der Phasen; sehr kurze Phasen bleiben mindestens 1 dp breit sichtbar.
        val minWidth = 1.dp.toPx()
        stages.forEach { stage ->
            val x0 = xPos(stage.start)
            val width = maxOf(xPos(stage.end) - x0, minWidth)
            drawRoundRect(
                levelColors[levels.indexOf(stage.level)],
                topLeft = Offset(x0, rowCenter(stage.level) - barHeight / 2f),
                size = Size(width, barHeight),
                cornerRadius = CornerRadius(2.dp.toPx()),
            )
        }
    }
}
