package de.achalmgucker.healthdataviewer.data

import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Zeitraum eines Kalendertags in einer bestimmten Zeitzone: von 00:00 Uhr (inklusive)
 * bis 00:00 Uhr des Folgetags (exklusive).
 *
 * An Tagen mit Zeitumstellung ist der Tag 23 bzw. 25 Stunden lang; deshalb werden die
 * Grenzen immer über [LocalDate.atStartOfDay] berechnet und nie durch Addition von 24 h.
 */
data class DayRange(
    val date: LocalDate,
    val zone: ZoneId,
    val start: Instant,
    val end: Instant,
) {
    /** Tatsächliche Länge des Tages (23, 24 oder 25 Stunden). */
    val duration: Duration get() = Duration.between(start, end)

    operator fun contains(instant: Instant): Boolean = !instant.isBefore(start) && instant.isBefore(end)

    /**
     * Position eines Zeitpunkts im Tag als Anteil 0.0 … 1.0 (für die x-Achse im Diagramm).
     * Zeitpunkte außerhalb des Tages werden auf den Rand begrenzt.
     */
    fun fractionOf(instant: Instant): Float {
        val total = duration.toMillis().toDouble()
        val offset = Duration.between(start, instant).toMillis().toDouble()
        return (offset / total).coerceIn(0.0, 1.0).toFloat()
    }

    /** Zeitpunkt der lokalen Uhrzeit [hour]:00 dieses Tages; 24 entspricht dem Tagesende. */
    fun instantAtLocalHour(hour: Int): Instant =
        if (hour >= 24) end else date.atTime(hour, 0).atZone(zone).toInstant()

    companion object {
        fun of(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): DayRange = DayRange(
            date = date,
            zone = zone,
            start = date.atStartOfDay(zone).toInstant(),
            end = date.plusDays(1).atStartOfDay(zone).toInstant(),
        )
    }
}
