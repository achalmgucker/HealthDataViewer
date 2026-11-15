package de.achalmgucker.healthdataviewer.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

class CalendarMathTest {

    @Test
    fun weekdays_startWithGivenDay() {
        assertEquals(DayOfWeek.MONDAY, CalendarMath.weekdays(DayOfWeek.MONDAY).first())
        assertEquals(DayOfWeek.SATURDAY, CalendarMath.weekdays(DayOfWeek.SUNDAY).last())
        assertEquals(7, CalendarMath.weekdays(DayOfWeek.MONDAY).toSet().size)
    }

    @Test
    fun november2026_mondayFirst() {
        // 1. November 2026 ist ein Sonntag -> 6 Leerzellen bei Wochenbeginn Montag.
        val cells = CalendarMath.monthCells(YearMonth.of(2026, 11), DayOfWeek.MONDAY)
        assertEquals(6, cells.takeWhile { it == null }.size)
        assertEquals(LocalDate.of(2026, 11, 1), cells[6])
        assertEquals(0, cells.size % 7)
        assertEquals(30, cells.count { it != null })
        assertEquals(LocalDate.of(2026, 11, 30), cells.last { it != null })
    }

    @Test
    fun november2026_sundayFirst() {
        val cells = CalendarMath.monthCells(YearMonth.of(2026, 11), DayOfWeek.SUNDAY)
        assertEquals(LocalDate.of(2026, 11, 1), cells.first())
        assertEquals(35, cells.size)
    }

    @Test
    fun february2027_fitsExactlyFourWeeks() {
        // 1. Februar 2027 ist ein Montag, 28 Tage -> genau 4 volle Wochen.
        val cells = CalendarMath.monthCells(YearMonth.of(2027, 2), DayOfWeek.MONDAY)
        assertEquals(28, cells.size)
        assertEquals(LocalDate.of(2027, 2, 1), cells.first())
    }

    @Test
    fun cellsAlignWithWeekday() {
        val cells = CalendarMath.monthCells(YearMonth.of(2026, 3), DayOfWeek.MONDAY)
        cells.forEachIndexed { index, date ->
            if (date != null) assertEquals(DayOfWeek.MONDAY.plus((index % 7).toLong()), date.dayOfWeek)
        }
        assertNull(cells.firstOrNull { it?.month != null && it.monthValue != 3 })
    }

    @Test
    fun monthsBetween() {
        assertEquals(0, CalendarMath.monthsBetween(YearMonth.of(2026, 11), YearMonth.of(2026, 11)))
        assertEquals(322, CalendarMath.monthsBetween(YearMonth.of(2000, 1), YearMonth.of(2026, 11)))
    }
}
