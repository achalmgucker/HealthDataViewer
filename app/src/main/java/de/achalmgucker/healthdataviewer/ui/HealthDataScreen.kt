package de.achalmgucker.healthdataviewer.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.contracts.ExerciseRouteRequestContract
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import de.achalmgucker.healthdataviewer.R
import de.achalmgucker.healthdataviewer.data.Availability
import de.achalmgucker.healthdataviewer.data.DayRange
import de.achalmgucker.healthdataviewer.data.ExerciseInterval
import de.achalmgucker.healthdataviewer.data.HealthMetric
import de.achalmgucker.healthdataviewer.ui.components.DateSelectorRow
import de.achalmgucker.healthdataviewer.ui.components.ExerciseDetailDialog
import de.achalmgucker.healthdataviewer.ui.components.HealthCalendarDialog
import de.achalmgucker.healthdataviewer.ui.components.HealthTopBar
import de.achalmgucker.healthdataviewer.ui.components.MetricCard

/** Main screen: health data of the selected day. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HealthDataScreen(
    viewModel: HealthViewModel,
    onOpenPlayStore: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onShowPrivacy: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val calendar by viewModel.calendar.collectAsStateWithLifecycle()
    val exerciseDetail by viewModel.exerciseDetail.collectAsStateWithLifecycle()
    val maxHeartRate by viewModel.maxHeartRate.collectAsStateWithLifecycle()
    var showDatePicker by rememberSaveable { mutableStateOf(false) }
    var autoRequested by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        PermissionController.createRequestPermissionResultContract()
    ) { viewModel.refresh() }
    val requestPermissions = { permissionLauncher.launch(viewModel.requestedPermissions) }
    // Health Connect dialog for sharing the GPS route of a single workout.
    val routeLauncher = rememberLauncherForActivityResult(ExerciseRouteRequestContract(), viewModel::onRouteConsentResult)

    // On the first start without any permission, show the Health Connect dialog right away.
    LaunchedEffect(state.permissionsChecked, state.grantedMetrics.isEmpty()) {
        if (state.permissionsChecked && state.grantedMetrics.isEmpty() && !autoRequested) {
            autoRequested = true
            requestPermissions()
        }
    }

    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            // The app bar and the date row stay in place while scrolling. Like the TopAppBar, their
            // shared background changes color as soon as content scrolls underneath.
            val barColors = TopAppBarDefaults.topAppBarColors()
            val isScrolled = scrollBehavior.state.overlappedFraction > 0.01f
            val background by animateColorAsState(
                targetValue = if (isScrolled) barColors.scrolledContainerColor else barColors.containerColor,
                label = "topBarBackground",
            )
            Column(Modifier.background(background)) {
                HealthTopBar(
                    onRefresh = viewModel::refresh,
                    onShowPrivacy = onShowPrivacy,
                    scrollBehavior = scrollBehavior,
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent,
                        scrolledContainerColor = Color.Transparent,
                    ),
                )
                DateSelectorRow(
                    date = state.date,
                    isToday = state.isToday,
                    onPreviousDay = viewModel::previousDay,
                    onNextDay = viewModel::nextDay,
                    onOpenDatePicker = { showDatePicker = true },
                    modifier = Modifier
                        .padding(start = 16.dp, end = 16.dp, bottom = 4.dp)
                        .daySwipe(
                            canGoForward = !state.isToday,
                            onPreviousDay = viewModel::previousDay,
                            onNextDay = viewModel::nextDay,
                        ),
                )
            }
        },
    ) { padding ->
        PullToRefreshBox(
            isRefreshing = state.isLoading && state.data.isNotEmpty(),
            onRefresh = viewModel::refresh,
            modifier = Modifier
                .padding(padding)
                .fillMaxSize(),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .daySwipe(
                        canGoForward = !state.isToday,
                        onPreviousDay = viewModel::previousDay,
                        onNextDay = viewModel::nextDay,
                    ),
            ) {
                content(
                    state = state,
                    onRetry = viewModel::refresh,
                    onRequestPermissions = requestPermissions,
                    onOpenPlayStore = onOpenPlayStore,
                    onOpenHealthConnect = onOpenHealthConnect,
                    onExerciseClick = viewModel::openExercise,
                )
            }
        }
    }

    exerciseDetail?.let { detail ->
        ExerciseDetailDialog(
            state = detail,
            maxHeartRate = maxHeartRate,
            onSetMaxHeartRate = viewModel::setMaxHeartRate,
            onRequestRoute = { if (detail.session.id.isNotBlank()) routeLauncher.launch(detail.session.id) },
            onDismiss = viewModel::closeExercise,
        )
    }

    if (showDatePicker) {
        HealthCalendarDialog(
            date = state.date,
            calendar = calendar,
            onMonthVisible = viewModel::loadMonth,
            onDismiss = { showDatePicker = false },
            onDateSelected = viewModel::selectDate,
        )
    }
}

/** Minimum distance of a horizontal swipe for the day to change. */
private val SwipeThreshold = 80.dp

/**
 * Day change via horizontal swipe: to the right for the previous day, to the left for the next
 * day (only if [canGoForward], i.e. not from today). Vertical scrolling is unaffected because
 * the gesture is only taken over once the horizontal touch slop is exceeded.
 */
private fun Modifier.daySwipe(
    canGoForward: Boolean,
    onPreviousDay: () -> Unit,
    onNextDay: () -> Unit,
): Modifier = composed {
    val currentCanGoForward by rememberUpdatedState(canGoForward)
    val currentOnPreviousDay by rememberUpdatedState(onPreviousDay)
    val currentOnNextDay by rememberUpdatedState(onNextDay)
    pointerInput(Unit) {
        val threshold = SwipeThreshold.toPx()
        var totalDrag = 0f
        detectHorizontalDragGestures(
            onDragStart = { totalDrag = 0f },
            onDragCancel = { totalDrag = 0f },
            onHorizontalDrag = { change, dragAmount ->
                totalDrag += dragAmount
                change.consume()
            },
            onDragEnd = {
                when {
                    totalDrag > threshold -> currentOnPreviousDay()
                    totalDrag < -threshold && currentCanGoForward -> currentOnNextDay()
                }
                totalDrag = 0f
            },
        )
    }
}

/** Content of the list depending on the state. */
private fun androidx.compose.foundation.lazy.LazyListScope.content(
    state: UiState,
    onRetry: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenPlayStore: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onExerciseClick: (ExerciseInterval) -> Unit,
) {
    when (state.availability) {
        null -> item { LoadingItem() }

        Availability.NEEDS_INSTALL_OR_UPDATE -> item {
            InfoCard(
                title = stringRes(R.string.hc_install_title),
                text = stringRes(R.string.hc_install_text),
                primaryAction = stringRes(R.string.hc_install_button) to onOpenPlayStore,
            )
        }

        Availability.UNAVAILABLE -> item {
            InfoCard(title = stringRes(R.string.hc_unavailable_title), text = stringRes(R.string.hc_unavailable_text))
        }

        Availability.AVAILABLE -> availableContent(state, onRetry, onRequestPermissions, onOpenHealthConnect, onExerciseClick)
    }
}

private fun androidx.compose.foundation.lazy.LazyListScope.availableContent(
    state: UiState,
    onRetry: () -> Unit,
    onRequestPermissions: () -> Unit,
    onOpenHealthConnect: () -> Unit,
    onExerciseClick: (ExerciseInterval) -> Unit,
) {
    if (!state.permissionsChecked) {
        item { LoadingItem() }
        return
    }
    if (state.grantedMetrics.isEmpty()) {
        item {
            InfoCard(
                title = stringRes(R.string.no_permissions_title),
                text = stringRes(R.string.no_permissions_text),
                primaryAction = stringRes(R.string.grant_permissions) to onRequestPermissions,
                secondaryAction = stringRes(R.string.open_health_connect) to onOpenHealthConnect,
            )
        }
        return
    }

    if (state.missingMetrics.isNotEmpty()) {
        item {
            InfoCard(
                text = { stringResource(R.string.missing_permissions_text, metricNames(state.missingMetrics)) },
                primaryAction = stringRes(R.string.request_again) to onRequestPermissions,
                secondaryAction = stringRes(R.string.open_health_connect) to onOpenHealthConnect,
            )
        }
    }

    if (state.showHistoryHint) {
        item {
            if (state.historyFeatureAvailable) {
                InfoCard(
                    text = stringRes(R.string.history_hint),
                    primaryAction = stringRes(R.string.request_history) to onRequestPermissions,
                )
            } else {
                InfoCard(text = stringRes(R.string.history_unsupported_hint))
            }
        }
    }

    if (state.error != null) {
        item {
            InfoCard(
                title = stringRes(R.string.error_title),
                text = { state.error.orEmpty() },
                primaryAction = stringRes(R.string.retry) to onRetry,
                isError = true,
            )
        }
    }

    if (state.isLoading && state.data.isEmpty()) {
        item { LoadingItem() }
        return
    }

    val day = DayRange.of(state.date)
    items(state.data, key = { it.metric.name }) { data ->
        MetricCard(data, day, onExerciseClick = onExerciseClick)
    }

    if (state.error == null && !state.isLoading && state.data.isEmpty()) {
        item {
            Text(
                stringResource(R.string.no_data_title),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(vertical = 24.dp).fillMaxWidth(),
            )
        }
    } else if (state.emptyMetrics.isNotEmpty() && state.data.isNotEmpty()) {
        item {
            Text(
                stringResource(R.string.no_data_for, metricNames(state.emptyMetrics)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(vertical = 8.dp),
            )
        }
    }
}

/** Shorthand for a string resource supplier. */
private fun stringRes(id: Int): @Composable () -> String = { stringResource(id) }

@Composable
private fun metricNames(metrics: List<HealthMetric>): String =
    metrics.map { stringResource(it.labelRes) }.joinToString(", ")

@Composable
private fun LoadingItem() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CircularProgressIndicator()
        Text(stringResource(R.string.loading), style = MaterialTheme.typography.bodyMedium)
    }
}

/** Info card with an optional title and up to two actions. */
@Composable
private fun InfoCard(
    text: @Composable () -> String,
    title: (@Composable () -> String)? = null,
    primaryAction: Pair<@Composable () -> String, () -> Unit>? = null,
    secondaryAction: Pair<@Composable () -> String, () -> Unit>? = null,
    isError: Boolean = false,
) {
    val colors = if (isError) {
        CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
        )
    } else {
        CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
    }
    Card(colors = colors, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (title != null) Text(title(), style = MaterialTheme.typography.titleMedium)
            Text(text(), style = MaterialTheme.typography.bodyMedium)
            if (primaryAction != null || secondaryAction != null) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    primaryAction?.let { (label, action) -> Button(onClick = action) { Text(label()) } }
                    secondaryAction?.let { (label, action) -> OutlinedButton(onClick = action) { Text(label()) } }
                }
            }
        }
    }
}
