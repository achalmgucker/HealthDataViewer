package de.achalmgucker.healthdataviewer.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import de.achalmgucker.healthdataviewer.data.Availability
import de.achalmgucker.healthdataviewer.data.DayRange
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

    private var loadJob: Job? = null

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
        refresh()
    }

    fun previousDay() = selectDate(_state.value.date.minusDays(1))

    fun nextDay() = selectDate(_state.value.date.plusDays(1))

    /**
     * Prüft Verfügbarkeit und Berechtigungen erneut und lädt die Daten des gewählten Tages.
     * Wird bei jedem Fortsetzen der Activity, nach der Berechtigungsanfrage und manuell aufgerufen.
     */
    fun refresh() {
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
    }
}
