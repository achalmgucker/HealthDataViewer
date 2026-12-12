package de.achalmgucker.healthdataviewer.data

import java.time.DayOfWeek
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Time span of a calendar day in a given time zone: from 00:00 (inclusive) to 00:00 of the
 * following day (exclusive).
 *
 * On days with a daylight saving time change the day is 23 or 25 hours long; the bounds are
 * therefore always computed via [LocalDate.atStartOfDay] and never by adding 24 h.
 *
 * [firstDayOfWeek] is the first day of the week of the app language; it determines the week whose
 * workout totals are shown for this day.
 */
data class DayRange(
    val date: LocalDate,
    val zone: ZoneId,
    val start: Instant,
    val end: Instant,
    val firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
) {
    /** Actual length of the day (23, 24 or 25 hours). */
    val duration: Duration get() = Duration.between(start, end)

    operator fun contains(instant: Instant): Boolean = !instant.isBefore(start) && instant.isBefore(end)

    /**
     * Position of an instant within the day as a fraction 0.0 … 1.0 (for the chart's x-axis).
     * Instants outside the day are clamped to the edge.
     */
    fun fractionOf(instant: Instant): Float {
        val total = duration.toMillis().toDouble()
        val offset = Duration.between(start, instant).toMillis().toDouble()
        return (offset / total).coerceIn(0.0, 1.0).toFloat()
    }

    /** Instant of the local time [hour]:00 on this day; 24 means the end of the day. */
    fun instantAtLocalHour(hour: Int): Instant =
        if (hour >= 24) end else date.atTime(hour, 0).atZone(zone).toInstant()

    companion object {
        fun of(
            date: LocalDate,
            zone: ZoneId = ZoneId.systemDefault(),
            firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
        ): DayRange = DayRange(
            date = date,
            zone = zone,
            start = date.atStartOfDay(zone).toInstant(),
            end = date.plusDays(1).atStartOfDay(zone).toInstant(),
            firstDayOfWeek = firstDayOfWeek,
        )
    }
}
