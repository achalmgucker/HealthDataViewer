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
import java.time.LocalDate
import java.time.YearMonth

/** Gesamter Zustand des Hauptbildschirms. */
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

    /** Tage, die mehr als 30 Tage zurückliegen, benötigen ggf. die History-Berechtigung. */
    val showHistoryHint: Boolean
        get() = !historyGranted && grantedMetrics.isNotEmpty() && date.isBefore(LocalDate.now().minusDays(30))

    val isToday: Boolean get() = date == LocalDate.now()
}

/**
 * Markierungen für den Kalender: Tage mit Training je Monat sowie Monate, die gerade geladen werden.
 */
data class CalendarState(
    val daysWithData: Map<YearMonth, Set<LocalDate>> = emptyMap(),
    val loadingMonths: Set<YearMonth> = emptySet(),
) {
    fun isKnown(month: YearMonth) = month in daysWithData || month in loadingMonths
}

/** Zustand der Detailansicht eines Trainings. */
data class ExerciseDetailState(
    val session: ExerciseInterval,
    val isLoading: Boolean = true,
    val details: ExerciseDetails? = null,
    val error: String? = null,
    /** Der Nutzer hat die Freigabe der Strecke im Health-Connect-Dialog abgelehnt. */
    val routeConsentDenied: Boolean = false,
)

class HealthViewModel(
    application: Application,
    private val savedStateHandle: SavedStateHandle,
) : AndroidViewModel(application) {

    private val repository = HealthConnectRepository(application)

    private val _state = MutableStateFlow(
        // Das gewählte Datum überlebt Konfigurationsänderungen und Prozess-Neustarts.
        UiState(date = savedStateHandle.get<Long>(KEY_DATE)?.let(LocalDate::ofEpochDay) ?: LocalDate.now())
    )
    val state: StateFlow<UiState> = _state.asStateFlow()

    private val _calendar = MutableStateFlow(CalendarState())
    val calendar: StateFlow<CalendarState> = _calendar.asStateFlow()

    private val settings = SettingsRepository(application)

    private val _exerciseDetail = MutableStateFlow<ExerciseDetailState?>(null)

    /** Geöffnete Detailansicht eines Trainings oder `null`. */
    val exerciseDetail: StateFlow<ExerciseDetailState?> = _exerciseDetail.asStateFlow()

    private val _maxHeartRate = MutableStateFlow(settings.maxHeartRate())

    /** Selbst eingegebener Maximalpuls für die Pulszonen oder `null`. */
    val maxHeartRate: StateFlow<Int?> = _maxHeartRate.asStateFlow()

    private var loadJob: Job? = null
    private var detailJob: Job? = null
    private val monthJobs = mutableMapOf<YearMonth, Job>()

    /** Alle Berechtigungen, die beim Anfragen an Health Connect übergeben werden. */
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
     * Prüft Verfügbarkeit und Berechtigungen erneut, verwirft die Kalendermarkierungen und lädt
     * die Daten des gewählten Tages. Wird bei jedem Fortsetzen der Activity, nach der
     * Berechtigungsanfrage und manuell aufgerufen.
     */
    fun refresh() {
        invalidateCalendar()
        loadDay()
    }

    /**
     * Lädt für den Kalender, an welchen Tagen des Monats mindestens ein Training vorliegt
     * (einmal pro Monat, danach aus dem Zwischenspeicher bis zum nächsten [refresh]).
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
                // Ohne Markierungen weiter; ein erneuter Versuch erfolgt beim nächsten refresh().
                emptySet()
            }
            _calendar.update {
                it.copy(daysWithData = it.daysWithData + (month to days), loadingMonths = it.loadingMonths - month)
            }
            monthJobs.remove(month)
        }
    }

    /** Öffnet die Detailansicht eines Trainings und lädt die zugehörigen Messwerte. */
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

    /** Ergebnis des Health-Connect-Dialogs zur Freigabe einer Strecke (`null` = abgelehnt). */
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

                val day = DayRange.of(_state.value.date)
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

        /** Datentypen, deren Tage im Kalender markiert werden: nur Trainings. */
        val CALENDAR_METRICS = setOf(HealthMetric.EXERCISE)
    }
}
