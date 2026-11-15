package de.achalmgucker.healthdataviewer.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.ui.CalendarState
import de.achalmgucker.healthdataviewer.ui.theme.HealthDataViewerTheme
import de.achalmgucker.healthdataviewer.util.CalendarMath
import de.achalmgucker.healthdataviewer.util.Formatters
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale

/** Frühester im Kalender erreichbarer Monat. */
private val MIN_MONTH: YearMonth = YearMonth.of(2000, 1)

/**
 * Datumsauswahl im Material-3-Stil, die Tage mit vorhandenen Gesundheitsdaten markiert.
 *
 * Der Material-3-`DatePicker` erlaubt keine Dekoration einzelner Tage, daher ist die
 * Monatsansicht hier selbst gebaut. Zukünftige Tage sind nicht auswählbar.
 *
 * @param calendar bereits geladene Markierungen je Monat
 * @param onMonthVisible wird für jeden angezeigten Monat aufgerufen, dessen Markierungen fehlen
 */
@Composable
fun HealthCalendarDialog(
    date: LocalDate,
    calendar: CalendarState,
    onMonthVisible: (YearMonth) -> Unit,
    onDismiss: () -> Unit,
    onDateSelected: (LocalDate) -> Unit,
) {
    val today = remember { LocalDate.now() }
    val maxMonth = remember { YearMonth.from(today) }
    var selected by rememberSaveable { mutableStateOf(date) }

    val pageCount = CalendarMath.monthsBetween(MIN_MONTH, maxMonth) + 1
    val pagerState = rememberPagerState(
        initialPage = CalendarMath.monthsBetween(MIN_MONTH, YearMonth.from(date)).coerceIn(0, pageCount - 1),
        pageCount = { pageCount },
    )
    val scope = rememberCoroutineScope()
    val visibleMonth = MIN_MONTH.plusMonths(pagerState.currentPage.toLong())

    // Markierungen für den sichtbaren Monat nachladen (auch nach einem Verwerfen durch refresh()).
    val known = calendar.isKnown(visibleMonth)
    LaunchedEffect(visibleMonth, known) {
        if (!known) onMonthVisible(visibleMonth)
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = MaterialTheme.shapes.extraLarge, tonalElevation = 6.dp) {
            Column(Modifier.padding(top = 20.dp, bottom = 8.dp)) {
                // Kopf: gewähltes Datum.
                Text(
                    stringResource(R.string.choose_date),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 24.dp),
                )
                Text(
                    Formatters.dateWithWeekday(selected),
                    style = MaterialTheme.typography.headlineSmall,
                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
                )
                HorizontalDivider()

                // Monatsnavigation.
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                ) {
                    Text(
                        monthTitle(visibleMonth),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 12.dp),
                    )
                    IconButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                        enabled = pagerState.currentPage > 0,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, stringResource(R.string.previous_month))
                    }
                    IconButton(
                        onClick = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } },
                        enabled = pagerState.currentPage < pageCount - 1,
                    ) {
                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, stringResource(R.string.next_month))
                    }
                }

                WeekdayHeader(Modifier.padding(horizontal = 12.dp))

                HorizontalPager(state = pagerState, beyondViewportPageCount = 0) { page ->
                    val month = MIN_MONTH.plusMonths(page.toLong())
                    MonthGrid(
                        month = month,
                        selected = selected,
                        today = today,
                        daysWithData = calendar.daysWithData[month].orEmpty(),
                        onDayClick = { selected = it },
                        modifier = Modifier.padding(horizontal = 12.dp),
                    )
                }

                // Ladeanzeige bzw. Legende.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .padding(horizontal = 24.dp),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    if (visibleMonth in calendar.loadingMonths) {
                        LinearProgressIndicator(Modifier.fillMaxWidth())
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            DataDot(MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                stringResource(R.string.calendar_legend),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // Aktionen.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = {
                        selected = today
                        scope.launch { pagerState.animateScrollToPage(pageCount - 1) }
                    }) { Text(stringResource(R.string.today)) }
                    Spacer(Modifier.weight(1f))
                    TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
                    TextButton(onClick = {
                        onDateSelected(selected)
                        onDismiss()
                    }) { Text(stringResource(R.string.ok)) }
                }
            }
        }
    }
}

/** Aktuelle Locale; über die Configuration gelesen, damit Compose Sprachwechsel bemerkt. */
@Composable
private fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

@Composable
private fun monthTitle(month: YearMonth): String {
    val locale = currentLocale()
    return remember(month, locale) { DateTimeFormatter.ofPattern("LLLL yyyy", locale).format(month) }
}

@Composable
private fun WeekdayHeader(modifier: Modifier = Modifier) {
    val locale = currentLocale()
    val weekdays = remember(locale) { CalendarMath.weekdays(WeekFields.of(locale).firstDayOfWeek) }
    Row(modifier.fillMaxWidth()) {
        weekdays.forEach { day ->
            Text(
                day.getDisplayName(TextStyle.NARROW_STANDALONE, locale),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .weight(1f)
                    .semantics { contentDescription = day.getDisplayName(TextStyle.FULL, locale) },
            )
        }
    }
}

/** Monatsraster; immer sechs Zeilen hoch, damit der Dialog beim Blättern nicht springt. */
@Composable
private fun MonthGrid(
    month: YearMonth,
    selected: LocalDate,
    today: LocalDate,
    daysWithData: Set<LocalDate>,
    onDayClick: (LocalDate) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = currentLocale()
    val cells = remember(month, locale) {
        val raw = CalendarMath.monthCells(month, WeekFields.of(locale).firstDayOfWeek)
        raw + List(42 - raw.size) { null }
    }
    Column(modifier.fillMaxWidth()) {
        cells.chunked(7).forEach { week ->
            Row(Modifier.fillMaxWidth()) {
                week.forEach { day ->
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        if (day != null) {
                            DayCell(
                                day = day,
                                isSelected = day == selected,
                                isToday = day == today,
                                hasData = day in daysWithData,
                                enabled = !day.isAfter(today),
                                onClick = { onDayClick(day) },
                            )
                        } else {
                            Spacer(Modifier.size(44.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DayCell(
    day: LocalDate,
    isSelected: Boolean,
    isToday: Boolean,
    hasData: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val textColor = when {
        isSelected -> colors.onPrimary
        isToday -> colors.primary
        else -> colors.onSurface
    }
    val dotColor = if (isSelected) colors.onPrimary else colors.primary
    val description = buildString {
        append(Formatters.dateWithWeekday(day))
        if (hasData) append(", ").append(stringResource(R.string.calendar_has_data))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .padding(2.dp)
            .alpha(if (enabled) 1f else 0.38f)
            .then(if (isSelected) Modifier.background(colors.primary, CircleShape) else Modifier)
            .then(if (isToday && !isSelected) Modifier.border(1.dp, colors.primary, CircleShape) else Modifier)
            .selectable(selected = isSelected, enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { contentDescription = description },
    ) {
        Text(
            "${day.dayOfMonth}",
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (hasData) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
        )
        if (hasData) {
            DataDot(dotColor, Modifier.align(Alignment.BottomCenter).padding(bottom = 4.dp))
        }
    }
}

@Composable
private fun DataDot(color: Color, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(5.dp)
            .background(color, CircleShape)
    )
}

@Preview(showBackground = true)
@Composable
private fun CalendarDialogPreview() {
    val today = LocalDate.now()
    val month = YearMonth.from(today)
    HealthDataViewerTheme(darkTheme = false) {
        HealthCalendarDialog(
            date = today,
            calendar = CalendarState(
                daysWithData = mapOf(month to (1..today.dayOfMonth step 3).map { month.atDay(it) }.toSet())
            ),
            onMonthVisible = {},
            onDismiss = {},
            onDateSelected = {},
        )
    }
}
