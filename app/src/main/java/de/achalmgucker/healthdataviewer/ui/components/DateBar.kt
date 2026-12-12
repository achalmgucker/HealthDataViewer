package de.achalmgucker.healthdataviewer.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.ui.currentLocale
import de.achalmgucker.healthdataviewer.util.Formatters
import java.time.LocalDate

/** Top bar with the app name plus refresh and privacy actions. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthTopBar(
    onRefresh: () -> Unit,
    onShowPrivacy: () -> Unit,
    scrollBehavior: TopAppBarScrollBehavior? = null,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
) {
    TopAppBar(
        colors = colors,
        title = { Text(stringResource(R.string.app_name)) },
        actions = {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Filled.Refresh, contentDescription = stringResource(R.string.refresh))
            }
            IconButton(onClick = onShowPrivacy) {
                Icon(Icons.Filled.Info, contentDescription = stringResource(R.string.privacy_policy))
            }
        },
        scrollBehavior = scrollBehavior,
    )
}

/**
 * Row with the selected date (tapping it opens the date picker) and arrows for paging.
 */
@Composable
fun DateSelectorRow(
    date: LocalDate,
    isToday: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
    onOpenDatePicker: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        IconButton(onClick = onPreviousDay) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = stringResource(R.string.previous_day))
        }
        FilledTonalButton(onClick = onOpenDatePicker) {
            Icon(Icons.Filled.DateRange, contentDescription = stringResource(R.string.choose_date))
            Spacer(Modifier.width(8.dp))
            Text(Formatters.dateWithWeekday(date, currentLocale()), maxLines = 1)
        }
        IconButton(onClick = onNextDay, enabled = !isToday) {
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = stringResource(R.string.next_day))
        }
    }
}
