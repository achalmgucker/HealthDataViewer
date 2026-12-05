package de.achalmgucker.healthdataviewer.util

import android.text.format.DateFormat
import java.text.NumberFormat
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.util.Locale

/** Formatierung gemäß Geräte-Locale. */
object Formatters {

    fun number(value: Double, decimals: Int, locale: Locale = Locale.getDefault()): String =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }.format(value)

    fun time(instant: Instant, zone: ZoneId = ZoneId.systemDefault(), locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(instant.atZone(zone))

    /** Uhrzeit; liegt der Zeitpunkt nicht am Tag [reference], wird zusätzlich das Datum angegeben. */
    fun timeOnDay(
        instant: Instant,
        reference: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale = Locale.getDefault(),
    ): String {
        val zoned = instant.atZone(zone)
        return if (zoned.toLocalDate() == reference) {
            time(instant, zone, locale)
        } else {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale).format(zoned)
        }
    }

    /** Datum mit Wochentag, z. B. „So., 15.11.2026“. */
    fun dateWithWeekday(date: LocalDate, locale: Locale = Locale.getDefault()): String {
        val weekday = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
        val formatted = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)
        return "$weekday, $formatted"
    }

    /** Kurzes Datum ohne Jahr, z. B. „30. Nov.“. */
    fun dayMonth(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale).format(date)

    /** Monat mit Jahr, z. B. „Dezember 2026“. */
    fun monthYear(date: LocalDate, locale: Locale = Locale.getDefault()): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMyyyy"), locale).format(date)

    /** Dauer als Minuten und Sekunden, z. B. „5:23“ (für das Tempo pro Kilometer). */
    fun minutesSeconds(duration: Duration): String {
        val seconds = duration.seconds
        return "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
    }

    /** Zerlegt eine Dauer in Stunden und Minuten (gerundet auf volle Minuten). */
    fun hoursAndMinutes(duration: Duration): Pair<Int, Int> {
        val minutes = (duration.seconds + 30) / 60
        return (minutes / 60).toInt() to (minutes % 60).toInt()
    }
}
