package de.achalmgucker.healthdataviewer.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme
import de.achalmgucker.healthdataviewer.util.AxisScale
import de.achalmgucker.healthdataviewer.ui.currentLocale
import de.achalmgucker.healthdataviewer.util.Formatters
import kotlin.math.sin

/**
 * A series of measurements for the chart.
 *
 * @property segments Contiguous segments of the series; no line is drawn between two segments
 *   (missing data). Each point is a pair of x position (fraction of the day, 0.0 … 1.0) and
 *   measured value.
 */
data class ChartSeries(
    val segments: List<List<Pair<Float, Double>>>,
    val color: Color,
) {
    val pointCount: Int get() = segments.sumOf { it.size }
}

/** x-axis label at position [fraction] (0.0 … 1.0). */
data class XLabel(val fraction: Float, val text: String)

/** From this number of points on, individual dots are no longer drawn, only the line. */
private const val MAX_DOTS = 120

/**
 * Custom-drawn y/t line chart: x-axis = time (usually of the day), y-axis = measured value.
 *
 * @param minPlotStart Minimum distance of the plot area from the left edge; this aligns the
 *   time axes of several charts stacked vertically.
 */
@Composable
fun LineChart(
    series: List<ChartSeries>,
    xLabels: List<XLabel>,
    modifier: Modifier = Modifier,
    height: Dp = 180.dp,
    contentDescription: String? = null,
    minPlotStart: Dp = 0.dp,
) {
    val allValues = series.flatMap { s -> s.segments.flatten().map { it.second } }
    if (allValues.isEmpty()) return

    val scale = remember(allValues) { AxisScale.of(allValues.min(), allValues.max(), maxTicks = 5) }
    val locale = currentLocale()
    val yLabels = remember(scale, locale) { scale.ticks.map { it to Formatters.number(it, scale.decimals, locale) } }

    val textMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall.copy(color = MaterialTheme.colorScheme.onSurfaceVariant)
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val axisColor = MaterialTheme.colorScheme.outline

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .semantics { if (contentDescription != null) this.contentDescription = contentDescription },
    ) {
        val yLayouts = yLabels.map { (value, text) -> value to textMeasurer.measure(text, labelStyle) }
        val xLayouts = xLabels.map { it.fraction to textMeasurer.measure(it.text, labelStyle) }
        val labelHeight = yLayouts.maxOf { it.second.size.height }.toFloat()

        val gap = 6.dp.toPx()
        val left = maxOf(yLayouts.maxOf { it.second.size.width } + gap, minPlotStart.toPx())
        val top = labelHeight / 2
        val bottom = size.height - labelHeight - gap
        val right = size.width - (xLayouts.lastOrNull()?.second?.size?.width ?: 0) / 2f
        val plotWidth = right - left
        val plotHeight = bottom - top

        fun xPos(fraction: Float) = left + fraction * plotWidth
        fun yPos(value: Double) = bottom - scale.fractionOf(value) * plotHeight

        // Horizontal grid lines with y labels.
        yLayouts.forEach { (value, layout) ->
            val y = yPos(value)
            drawLine(gridColor, Offset(left, y), Offset(right, y), strokeWidth = 1.dp.toPx())
            drawText(layout, topLeft = Offset(left - gap - layout.size.width, y - layout.size.height / 2f))
        }
        // Vertical guide lines with time labels.
        xLayouts.forEach { (fraction, layout) ->
            val x = xPos(fraction)
            drawLine(gridColor, Offset(x, top), Offset(x, bottom), strokeWidth = 1.dp.toPx())
            drawText(layout, topLeft = Offset(x - layout.size.width / 2f, bottom + gap))
        }
        // Axes.
        drawLine(axisColor, Offset(left, bottom), Offset(right, bottom), strokeWidth = 1.dp.toPx())
        drawLine(axisColor, Offset(left, top), Offset(left, bottom), strokeWidth = 1.dp.toPx())

        // Series.
        series.forEach { s ->
            val showAllDots = s.pointCount <= MAX_DOTS
            s.segments.forEach { segment ->
                val offsets = segment.map { (x, v) -> Offset(xPos(x), yPos(v)) }
                if (offsets.size > 1) {
                    val path = Path().apply {
                        moveTo(offsets.first().x, offsets.first().y)
                        offsets.drop(1).forEach { lineTo(it.x, it.y) }
                    }
                    drawPath(
                        path, s.color,
                        style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }
                // Always show single, isolated values as a dot, otherwise they would be invisible.
                if (showAllDots || offsets.size == 1) {
                    offsets.forEach { drawCircle(s.color, radius = 3.dp.toPx(), center = it) }
                }
            }
        }
    }
}

/** Default x-axis labels: 0, 6, 12, 18 and 24 o'clock. */
fun defaultHourLabels(fractionOfHour: (Int) -> Float): List<XLabel> =
    listOf(0, 6, 12, 18, 24).map { XLabel(fractionOfHour(it), "$it") }

@Preview(showBackground = true)
@Composable
private fun LineChartPreview() {
    HealthDataViewerTheme(darkTheme = false) {
        LineChart(
            series = listOf(
                ChartSeries(
                    segments = listOf(
                        (0..15).map { i -> i / 48f to 70.0 + 15 * sin(i / 5.0) },
                        (24..47).map { i -> i / 48f to 70.0 + 15 * sin(i / 5.0) },
                    ),
                    color = MaterialTheme.colorScheme.primary,
                )
            ),
            xLabels = defaultHourLabels { it / 24f },
        )
    }
}
