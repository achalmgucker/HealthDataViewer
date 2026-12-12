package de.achalmgucker.healthdataviewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.achalmgucker.healthdataviewer.data.Availability
import de.achalmgucker.healthdataviewer.data.DayRange
import de.achalmgucker.healthdataviewer.data.ExerciseDetails
import de.achalmgucker.healthdataviewer.data.ExerciseInterval
import de.achalmgucker.healthdataviewer.data.RouteState
import de.achalmgucker.healthdataviewer.data.SettingsRepository
import de.achalmgucker.healthdataviewer.data.toRoutePoints
import androidx.health.connect.client.records.ExerciseRoute
import de.achalmgucker.healthdataviewer.data.HealthConnectRepository
import de.achalmgucker.healthdataviewer.data.HealthMetric
import de.achalmgucker.healthdataviewer.data.MetricData
import de.achalmgucker.healthdataviewer.data.hasData
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth

/** Complete state of the main screen. */
data class UiState(
    val date: LocalDate,
    val availability: Availability? = null,
    val grantedMetrics: Set<HealthMetric> = emptySet(),
    val historyGranted: Boolean = false,
    val historyFeatureAvailable: Boolean = false,
    val permissionsChecked: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
    val data: List<MetricData> = emptyList(),
    val emptyMetrics: List<HealthMetric> = emptyList(),
) {
    val missingMetrics: List<HealthMetric> get() = HealthMetric.entries.filter { it !in grantedMetrics }

    /** Days more than 30 days ago may require the history permission. */
    val showHistoryHint: Boolean
        get() = !historyGranted && grantedMetrics.isNotEmpty() && date.isBefore(LocalDate.now().minusDays(30))

    val isToday: Boolean get() = date == LocalDate.now()
}

/**
 * Calendar markers: days with workouts per month, plus the months currently being loaded.
 */
data class CalendarState(
    val daysWithData: Map<YearMonth, Set<LocalDate>> = emptyMap(),
    val loadingMonths: Set<YearMonth> = emptySet(),
) {
    fun isKnown(month: YearMonth) = month in daysWithData || month in loadingMonths
}

/** State of the detail view of a workout. */
data class ExerciseDetailState(
    val session: ExerciseInterval,
    val isLoading: Boolean = true,
    val details: ExerciseDetails? = null,
    val error: String? = null,
    /** The user declined to share the route in the Health Connect dialog. */
    val routeConsentDenied: Boolean = false,
)

class HealthViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    private val repository = HealthConnectRepository(application)

    private val _state = MutableStateFlow(
        // The selected date survives configuration changes and process restarts.
        UiState(date = savedStateHandle.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay) ?: LocalDate.now())
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _calendar = MutableStateFlow(CalendarState())
    val calendar: StateFlow<CalendarState> = _calendar.asStateFlow()

    private val settings = SettingsRepository(application)

    private val _exerciseDetail = MutableStateFlow<ExerciseDetailState?>(null)

    /** Open detail view of a workout, or `null`. */
    val exerciseDetail: StateFlow<ExerciseDetailState?> = _exerciseDetail.asStateFlow()

    private val _maxHeartRate = MutableStateFlow(settings.maxHeartRate())

    /** User-entered maximum heart rate for the heart rate zones, or `null`. */
    val maxHeartRate: StateFlow<Int?> = _maxHeartRate.asStateFlow()

    /**
     * First day of the week of the app language, for the weekly workout totals. The UI sets it
     * from its configuration ([setFirstDayOfWeek]) before loading.
     */
    private var firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY

    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private val monthJobs = mutableMapOf<YearMonth, Job>()

    /** All permissions passed to Health Connect when requesting access. */
    val requestedPermissions: Set<String>
        get() = buildSet {
            addAll(HealthConnectRepository.metricPermissions)
            if (_state.value.historyFeatureAvailable) add(HealthConnectRepository.HISTORY_PERMISSION)
        }

    fun selectDate(date: LocalDate) {
        val clamped = minOf(date, LocalDate.now())
        savedStateHandle[KEY_DATE] = clamped.toEpochDay()
        _state.update { it.copy(date = clamped) }
        loadDay()
    }

    fun previousDay() = selectDate(_state.value.date.minusDays(1))

    fun nextDay() = selectDate(_state.value.date.plusDays(1))

    /**
     * Sets the first day of the week of the app language; it takes effect with the next load.
     * The UI calls it before every [refresh] on resume, and a language switch recreates the
     * activity, so the weekly totals always match the current language.
     */
    fun setFirstDayOfWeek(day: DayOfWeek) {
        firstDayOfWeek = day
    }

    /**
     * Checks availability and permissions again, discards the calendar markers and loads the
     * data of the selected day. Called on every resume of the activity, after the permission
     * request and manually.
     */
    fun refresh() {
        invalidateCalendar()
        loadDay()
    }

    /**
     * Loads for the calendar on which days of the month there is at least one workout
     * (once per month, then from the cache until the next [refresh]).
     */
    fun loadMonth(month: YearMonth) {
        if (_calendar.value.isKnown(month)) return
        val metrics = _state.value.grantedMetrics intersect CALENDAR_METRICS
        if (_state.value.availability != Availability.AVAILABLE || metrics.isEmpty()) {
            _calendar.update { it.copy(daysWithData = it.daysWithData + (month to emptySet())) }
            return
        }
        _calendar.update { it.copy(loadingMonths = it.loadingMonths + month) }
        monthJobs[month] = viewModelScope.launch {
            val days = try {
                repository.daysWithData(metrics, month)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Continue without markers; the next refresh() tries again.
                emptySet()
            }
            _calendar.update {
                it.copy(daysWithData = it.daysWithData + (month to days), loadingMonths = it.loadingMonths - month)
            }
            monthJobs.remove(month)
        }
    }

    /** Opens the detail view of a workout and loads its measurements. */
    fun openExercise(session: ExerciseInterval) {
        detailJob?.cancel()
        _exerciseDetail.value = ExerciseDetailState(session)
        detailJob = viewModelScope.launch {
            try {
                val details = repository.readExerciseDetails(session, _state.value.grantedMetrics)
                _exerciseDetail.update { it?.copy(isLoading = false, details = details) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _exerciseDetail.update {
                    it?.copy(isLoading = false, error = e.localizedMessage ?: e.javaClass.simpleName)
                }
            }
        }
    }

    /** Result of the Health Connect dialog for sharing a route (`null` = declined). */
    fun onRouteConsentResult(route: ExerciseRoute?) {
        _exerciseDetail.update { detail ->
            val details = detail?.details ?: return@update detail
            val points = route?.toRoutePoints().orEmpty()
            when {
                route == null -> detail.copy(routeConsentDenied = true)
                points.size >= 2 -> detail.copy(details = details.copy(route = RouteState.Data(points)), routeConsentDenied = false)
                else -> detail.copy(details = details.copy(route = RouteState.NoData), routeConsentDenied = false)
            }
        }
    }

    fun closeExercise() {
        detailJob?.cancel()
        _exerciseDetail.value = null
    }

    fun setMaxHeartRate(value: Int?) {
        settings.setMaxHeartRate(value)
        _maxHeartRate.value = value
    }

    private fun invalidateCalendar() {
        monthJobs.values.forEach { it.cancel() }
        monthJobs.clear()
        _calendar.value = CalendarState()
    }

    private fun loadDay() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null) }
            try {
                val availability = repository.availability()
                if (availability != Availability.AVAILABLE) {
                    _state.update {
                        it.copy(availability = availability, isLoading = false, data = emptyList(), emptyMetrics = emptyList())
                    }
                    return@launch
                }
                val granted = repository.grantedPermissions()
                val grantedMetrics = HealthMetric.entries.filter { it.readPermission in granted }.toSet()
                _state.update {
                    it.copy(
                        availability = availability,
                        grantedMetrics = grantedMetrics,
                        historyGranted = HealthConnectRepository.HISTORY_PERMISSION in granted,
                        historyFeatureAvailable = repository.isHistoryFeatureAvailable(),
                        permissionsChecked = true,
                    )
                }

                val day = DayRange.of(_state.value.date, firstDayOfWeek = firstDayOfWeek)
                val result = repository.readDay(grantedMetrics, day)
                val withData = result.data.filter { it.hasData() }
                _state.update {
                    it.copy(
                        isLoading = false,
                        grantedMetrics = grantedMetrics - result.deniedMetrics,
                        data = withData.sortedBy { d -> d.metric.ordinal },
                        emptyMetrics = (grantedMetrics - result.deniedMetrics)
                            .filter { m -> withData.none { d -> d.metric == m } }
                            .sortedBy { m -> m.ordinal },
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(isLoading = false, error = e.localizedMessage ?: e.javaClass.simpleName) }
            }
        }
    }

    private companion object {
        const val KEY_DATE = "selected_date"

        /** Data types whose days are marked in the calendar: workouts only. */
        val CALENDAR_METRICS = setOf(HealthMetric.EXERCISE)
    }
}
