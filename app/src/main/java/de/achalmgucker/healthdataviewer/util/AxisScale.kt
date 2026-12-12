package de.achalmgucker.healthdataviewer.util

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * y-axis scaling with "round" tick values (1, 2, 2.5 or 5 × 10ⁿ).
 *
 * @property min lower bound of the axis (≤ smallest data value)
 * @property max upper bound of the axis (≥ largest data value)
 * @property step distance between two ticks
 */
data class AxisScale(val min: Double, val max: Double, val step: Double) {

    /** All tick values from [min] to [max]. */
    val ticks: List<Double>
        get() {
            val count = ((max - min) / step).let { kotlin.math.round(it) }.toInt()
            return (0..count).map { min + it * step }
        }

    /** Sensible number of decimal places for the tick labels. */
    val decimals: Int
        get() = (0..6).firstOrNull { !isFraction(step * 10.0.pow(it)) } ?: 6

    /** Position of a value on the axis as a fraction 0.0 (bottom) … 1.0 (top). */
    fun fractionOf(value: Double): Float = ((value - min) / (max - min)).toFloat()

    companion object {
        private val NICE_STEPS = doubleArrayOf(1.0, 2.0, 2.5, 5.0, 10.0)

        private fun isFraction(v: Double) = abs(v - kotlin.math.round(v)) > 1e-6

        /**
         * Computes an axis for the value range [dataMin]…[dataMax] with at most [maxTicks]
         * ticks (at least 3 where sensible).
         */
        fun of(dataMin: Double, dataMax: Double, maxTicks: Int = 5): AxisScale {
            require(maxTicks >= 2) { "maxTicks must be at least 2" }
            var lo = minOf(dataMin, dataMax)
            var hi = max(dataMin, dataMax)
            if (hi - lo < 1e-9) {
                // Only one value (or all equal): widen the range symmetrically.
                val pad = if (abs(lo) < 1e-9) 1.0 else abs(lo) * 0.1
                lo -= pad
                hi += pad
            }
            val rawStep = (hi - lo) / (maxTicks - 1)
            val magnitude = 10.0.pow(floor(log10(rawStep)))
            for (factor in NICE_STEPS) {
                val step = factor * magnitude
                val axisMin = floor(lo / step + 1e-9) * step
                val axisMax = ceil(hi / step - 1e-9) * step
                if (kotlin.math.round((axisMax - axisMin) / step) + 1 <= maxTicks) {
                    return AxisScale(axisMin, axisMax, step)
                }
            }
            // Cannot happen because of the factor 10; only a safeguard.
            val step = 10.0 * magnitude * 2
            return AxisScale(floor(lo / step) * step, ceil(hi / step) * step, step)
        }
    }
}
