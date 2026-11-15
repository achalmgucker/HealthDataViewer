package de.achalmgucker.healthdataviewer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.util.Locale

class AxisScaleTest {

    private fun assertCovers(scale: AxisScale, min: Double, max: Double) {
        assertTrue("min ${scale.min} > $min", scale.min <= min)
        assertTrue("max ${scale.max} < $max", scale.max >= max)
    }

    @Test
    fun heartRateRange_getsRoundTicks() {
        val scale = AxisScale.of(58.0, 143.0)
        assertCovers(scale, 58.0, 143.0)
        assertEquals(listOf(50.0, 75.0, 100.0, 125.0, 150.0), scale.ticks)
        assertEquals(0, scale.decimals)
    }

    @Test
    fun tickCount_isBetween3And5() {
        listOf(0.0 to 10.0, 72.1 to 78.9, 0.0 to 12345.0, 95.0 to 99.0, -3.0 to 7.0).forEach { (lo, hi) ->
            val scale = AxisScale.of(lo, hi, maxTicks = 5)
            assertCovers(scale, lo, hi)
            assertTrue("ticks for $lo..$hi: ${scale.ticks}", scale.ticks.size in 3..5)
        }
    }

    @Test
    fun smallRange_usesDecimals() {
        val scale = AxisScale.of(78.2, 78.9)
        assertCovers(scale, 78.2, 78.9)
        assertEquals(1, scale.decimals)
    }

    @Test
    fun equalValues_areExpanded() {
        val scale = AxisScale.of(80.0, 80.0)
        assertTrue(scale.min < 80.0 && scale.max > 80.0)
        val zero = AxisScale.of(0.0, 0.0)
        assertTrue(zero.min < 0.0 && zero.max > 0.0)
    }

    @Test
    fun fractionOf_mapsBoundsToZeroAndOne() {
        val scale = AxisScale.of(0.0, 100.0)
        assertEquals(0f, scale.fractionOf(scale.min), 0f)
        assertEquals(1f, scale.fractionOf(scale.max), 0f)
    }

    @Test
    fun formatters_numberAndDuration() {
        assertEquals("1.234,5", Formatters.number(1234.5, 1, Locale.GERMANY))
        assertEquals("1,234.50", Formatters.number(1234.5, 2, Locale.US))
        assertEquals(7 to 32, Formatters.hoursAndMinutes(Duration.ofMinutes(452)))
        assertEquals(1 to 0, Formatters.hoursAndMinutes(Duration.ofSeconds(3599)))
    }
}
