package de.achalmgucker.healthdataviewer.data

import java.time.Duration

/**
 * Splits a series of measurements at gaps so that the chart does not draw a line across
 * periods without measurements.
 */
object GapSplitter {

    /** Default: more than one hour between two measurements counts as a gap. */
    val DEFAULT_MAX_GAP: Duration = Duration.ofHours(1)

    /**
     * Splits the (chronologically sorted) [points] into contiguous segments. A new segment
     * starts when the distance to the previous point is **greater** than [maxGap].
     */
    fun split(points: List<DataPoint>, maxGap: Duration = DEFAULT_MAX_GAP): List<List<DataPoint>> {
        if (points.isEmpty()) return emptyList()
        val segments = mutableListOf(mutableListOf(points.first()))
        points.zipWithNext().forEach { (previous, current) ->
            if (Duration.between(previous.time, current.time) > maxGap) {
                segments += mutableListOf(current)
            } else {
                segments.last() += current
            }
        }
        return segments
    }
}
