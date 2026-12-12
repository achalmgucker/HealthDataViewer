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

/**
 * Locale-dependent formatting. Callers pass the locale of the current configuration (in Compose:
 * [de.achalmgucker.healthdataviewer.ui.currentLocale]), never `Locale.getDefault()`: with a per-app
 * language the default locale of a cached process can still be the previous language.
 */
object Formatters {

    fun number(value: Double, decimals: Int, locale: Locale): String =
        NumberFormat.getNumberInstance(locale).apply {
            minimumFractionDigits = decimals
            maximumFractionDigits = decimals
        }.format(value)

    fun time(instant: Instant, zone: ZoneId = ZoneId.systemDefault(), locale: Locale): String =
        DateTimeFormatter.ofLocalizedTime(FormatStyle.SHORT).withLocale(locale).format(instant.atZone(zone))

    /** Time of day; if the instant is not on the day [reference], the date is added. */
    fun timeOnDay(
        instant: Instant,
        reference: LocalDate,
        zone: ZoneId = ZoneId.systemDefault(),
        locale: Locale,
    ): String {
        val zoned = instant.atZone(zone)
        return if (zoned.toLocalDate() == reference) {
            time(instant, zone, locale)
        } else {
            DateTimeFormatter.ofLocalizedDateTime(FormatStyle.SHORT).withLocale(locale).format(zoned)
        }
    }

    /** Date with weekday, e.g. "Sun, Nov 15, 2026" or "So., 15.11.2026". */
    fun dateWithWeekday(date: LocalDate, locale: Locale): String {
        val weekday = date.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, locale)
        val formatted = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale).format(date)
        return "$weekday, $formatted"
    }

    /** Short date without year, e.g. "Nov 30" or "30. Nov.". */
    fun dayMonth(date: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "dMMM"), locale).format(date)

    /** Month with year, e.g. "December 2026". */
    fun monthYear(date: LocalDate, locale: Locale): String =
        DateTimeFormatter.ofPattern(DateFormat.getBestDateTimePattern(locale, "MMMMyyyy"), locale).format(date)

    /** Duration as minutes and seconds, e.g. "5:23" (for the pace per kilometer). */
    fun minutesSeconds(duration: Duration): String {
        val seconds = duration.seconds
        return "%d:%02d".format(Locale.ROOT, seconds / 60, seconds % 60)
    }

    /** Splits a duration into hours and minutes (rounded to full minutes). */
    fun hoursAndMinutes(duration: Duration): Pair<Int, Int> {
        val minutes = (duration.seconds + 30) / 60
        return (minutes / 60).toInt() to (minutes % 60).toInt()
    }
}
