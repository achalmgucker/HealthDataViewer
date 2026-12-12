package de.achalmgucker.healthdataviewer.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import java.time.DayOfWeek
import java.time.temporal.WeekFields
import java.util.Locale

/**
 * Locale of the current configuration, i.e. the app language (per-app setting or system).
 *
 * Use this for all formatting instead of `Locale.getDefault()`. When the app language is changed
 * while the activity is closed but the process is still cached, the default locale keeps the
 * previous language, whereas the configuration (and thus the string resources) already uses the
 * new one.
 */
@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** First day of the week of the app language (e.g. Monday in German, Sunday in US English). */
@Composable
@ReadOnlyComposable
fun currentFirstDayOfWeek(): DayOfWeek = WeekFields.of(currentLocale()).firstDayOfWeek
