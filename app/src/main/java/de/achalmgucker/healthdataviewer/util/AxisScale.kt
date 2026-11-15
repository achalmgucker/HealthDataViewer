package de.achalmgucker.healthdataviewer.util

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow

/**
 * Skalierung der y-Achse mit „runden“ Beschriftungswerten (1, 2, 2,5 oder 5 × 10ⁿ).
 *
 * @property min untere Grenze der Achse (≤ kleinster Datenwert)
 * @property max obere Grenze der Achse (≥ größter Datenwert)
 * @property step Abstand zwischen zwei Beschriftungen
 */
data class AxisScale(val min: Double, val max: Double, val step: Double) {

    /** Alle Beschriftungswerte von [min] bis [max]. */
    val ticks: List<Double>
        get() {
            val count = ((max - min) / step).let { kotlin.math.round(it) }.toInt()
            return (0..count).map { min + it * step }
        }

    /** Sinnvolle Anzahl Nachkommastellen für die Beschriftung. */
    val decimals: Int
        get() = (0..6).firstOrNull { !isFraction(step * 10.0.pow(it)) } ?: 6

    /** Position eines Werts auf der Achse als Anteil 0.0 (unten) … 1.0 (oben). */
    fun fractionOf(value: Double): Float = ((value - min) / (max - min)).toFloat()

    companion object {
        private val NICE_STEPS = doubleArrayOf(1.0, 2.0, 2.5, 5.0, 10.0)

        private fun isFraction(v: Double) = abs(v - kotlin.math.round(v)) > 1e-6

        /**
         * Berechnet eine Achse für den Wertebereich [dataMin]…[dataMax] mit höchstens
         * [maxTicks] Beschriftungen (mindestens 3, sofern sinnvoll).
         */
        fun of(dataMin: Double, dataMax: Double, maxTicks: Int = 5): AxisScale {
            require(maxTicks >= 2) { "maxTicks muss mindestens 2 sein" }
            var lo = minOf(dataMin, dataMax)
            var hi = max(dataMin, dataMax)
            if (hi - lo < 1e-9) {
                // Nur ein Wert (oder alle gleich): Bereich symmetrisch aufweiten.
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
            // Kann wegen des Faktors 10 nicht auftreten, dient nur als Absicherung.
            val step = 10.0 * magnitude * 2
            return AxisScale(floor(lo / step) * step, ceil(hi / step) * step, step)
        }
    }
}
