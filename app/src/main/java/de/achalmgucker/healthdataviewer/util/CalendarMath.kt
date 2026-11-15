package de.achalmgucker.healthdataviewer.util

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

/** Reine Kalenderlogik für die Monatsansicht (ohne Android-Abhängigkeiten, testbar). */
object CalendarMath {

    /** Wochentage in Anzeigereihenfolge, beginnend mit [firstDayOfWeek]. */
    fun weekdays(firstDayOfWeek: DayOfWeek): List<DayOfWeek> = (0L until 7L).map { firstDayOfWeek.plus(it) }

    /**
     * Zellen des Monatsrasters, zeilenweise: führende `null`s bis zum ersten Tag, dann alle Tage
     * des Monats, aufgefüllt mit `null` auf volle Wochen.
     */
    fun monthCells(month: YearMonth, firstDayOfWeek: DayOfWeek): List<LocalDate?> {
        val first = month.atDay(1)
        val leading = (first.dayOfWeek.value - firstDayOfWeek.value + 7) % 7
        val days = (1..month.lengthOfMonth()).map { month.atDay(it) }
        val cells = List(leading) { null } + days
        val trailing = (7 - cells.size % 7) % 7
        return cells + List(trailing) { null }
    }

    /** Anzahl Monate von [from] bis [to] (positiv, wenn [to] später liegt). */
    fun monthsBetween(from: YearMonth, to: YearMonth): Int = ChronoUnit.MONTHS.between(from, to).toInt()
}
