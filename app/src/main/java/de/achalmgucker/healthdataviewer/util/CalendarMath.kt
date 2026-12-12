package de.achalmgucker.healthdataviewer.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Pure calendar logic for the month view (no Android dependencies, testable). */
object CalendarMath {

    /** Weekdays in display order, starting with [firstDayOfWeek]. */
    fun weekdays(firstDayOfWeek: DayOfWeek): List<DayOfWeek> = (0L until 7L).map { firstDayOfWeek.plus(it) }

    /**
     * Cells of the month grid, row by row: leading `null`s up to the first day, then all days of
     * the month, padded with `null` to full weeks.
     */
    fun monthCells(month: YearMonth, firstDayOfWeek: DayOfWeek): List<LocalDate?> {
        val first = month.atDay(1)
        val leading = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
        val cells = List(leading) { null } + days
        val trailing = (7 - cells.size % 7) % 7
        return cells + List(trailing) { null }
    }

    /** Number of months from [from] to [to] (positive if [to] is later). */
    fun monthsBetween(from: YearMonth, to: YearMonth): Int = ChronoUnit.MONTHS.between(from, to).toInt()
}
