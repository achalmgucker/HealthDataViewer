package de.achalmgucker.healthdataviewer.data

import android.content.Context
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId

/** Verfügbarkeit von Health Connect auf dem Gerät. */
enum class Availability {
    /** Health Connect kann verwendet werden. */
    AVAILABLE,

    /** Android 13: Die Health-Connect-App fehlt oder muss aktualisiert werden. */
    NEEDS_INSTALL_OR_UPDATE,

    /** Das Gerät unterstützt Health Connect nicht. */
    UNAVAILABLE,
}

/** Ergebnis einer Abfrage: gelesene Daten sowie Datentypen, deren Berechtigung entzogen wurde. */
data class DayReadResult(
    val data: List<MetricData>,
    val deniedMetrics: Set<HealthMetric>,
)

/**
 * Kapselt den gesamten (ausschließlich lesenden) Zugriff auf Health Connect.
 */
class HealthConnectRepository(private val context: Context) {

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    fun availability(): Availability = when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)) {
        HealthConnectClient.SDK_AVAILABLE -> Availability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Availability.NEEDS_INSTALL_OR_UPDATE
        else -> Availability.UNAVAILABLE
    }

    suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    /** Ob die installierte Health-Connect-Version das Lesen älterer Daten unterstützt. */
    fun isHistoryFeatureAvailable(): Boolean =
        client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    /** Liest die Daten aller übergebenen Datentypen für einen Tag (parallel). */
    suspend fun readDay(metrics: Collection<HealthMetric>, day: DayRange): DayReadResult = coroutineScope {
        val results = metrics.map { metric ->
            async {
                try {
                    metric to metric.reader.read(client, metric, day)
                } catch (_: SecurityException) {
                    // Berechtigung wurde zwischenzeitlich entzogen.
                    metric to null
                }
            }
        }.awaitAll()
        DayReadResult(
            data = results.mapNotNull { it.second },
            deniedMetrics = results.filter { it.second == null }.map { it.first }.toSet(),
        )
    }

    /**
     * Liest die Daten für die Detailansicht eines Trainings: Pulswerte sowie Distanz, aktive
     * Kalorien und Schritte im Zeitraum des Trainings. Health Connect führt dabei Daten mehrerer
     * Quellen (z. B. Uhr und Handy) nach der eingestellten Priorität zusammen. Datentypen ohne
     * Berechtigung werden übersprungen und in [ExerciseDetails.missingMetrics] gemeldet.
     */
    suspend fun readExerciseDetails(
        session: ExerciseInterval,
        granted: Set<HealthMetric>,
    ): ExerciseDetails = coroutineScope {
        val heartRate = async {
            if (HealthMetric.HEART_RATE in granted) {
                MetricReaders.heartRateSamples(client, session.start, session.end)
            } else {
                emptyList()
            }
        }
        val metrics = buildSet {
            if (HealthMetric.DISTANCE in granted) add(DistanceRecord.DISTANCE_TOTAL)
            if (HealthMetric.ACTIVE_CALORIES in granted) add(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)
            if (HealthMetric.STEPS in granted) add(StepsRecord.COUNT_TOTAL)
        }
        val aggregates = async {
            if (metrics.isEmpty()) null
            else client.aggregate(AggregateRequest(metrics, TimeRangeFilter.between(session.start, session.end)))
        }
        val parts = async { readSessionParts(session) }
        val result = aggregates.await()
        val (route, segments, laps) = parts.await()
        ExerciseDetails(
            session = session,
            heartRate = heartRate.await(),
            distanceKm = result?.get(DistanceRecord.DISTANCE_TOTAL)?.inKilometers,
            activeKcal = result?.get(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL)?.inKilocalories,
            steps = result?.get(StepsRecord.COUNT_TOTAL),
            missingMetrics = DETAIL_METRICS - granted,
            route = route,
            segments = segments,
            laps = laps,
        )
    }

    /** Was ein Training selbst enthält: GPS-Strecke, Abschnitte und Runden. */
    private data class SessionParts(
        val route: RouteState,
        val segments: List<ExerciseSegmentInfo>,
        val laps: List<ExerciseLapInfo>,
    )

    /**
     * Liest das Training erneut, um Strecke, Abschnitte und Runden zu erhalten. Strecken anderer
     * Apps gibt Health Connect nur frei, wenn `READ_EXERCISE_ROUTES` erteilt ist oder der Nutzer
     * pro Training zustimmt; sonst [RouteState.ConsentRequired]. Fehler führen nicht zum Abbruch
     * der Detailansicht.
     */
    private suspend fun readSessionParts(session: ExerciseInterval): SessionParts {
        val empty = SessionParts(RouteState.NoData, emptyList(), emptyList())
        if (session.id.isBlank()) return empty
        return try {
            val record = client.readRecord(ExerciseSessionRecord::class, session.id).record
            val route = when (val result = record.exerciseRouteResult) {
                is ExerciseRouteResult.Data -> result.exerciseRoute.toRoutePoints()
                    .let { if (it.size >= 2) RouteState.Data(it) else RouteState.NoData }
                is ExerciseRouteResult.ConsentRequired -> RouteState.ConsentRequired
                else -> RouteState.NoData
            }
            SessionParts(
                route = route,
                segments = record.segments
                    .map { ExerciseSegmentInfo(it.startTime, it.endTime, it.segmentType, it.repetitions) }
                    .sortedBy { it.start },
                laps = record.laps
                    .map { ExerciseLapInfo(it.startTime, it.endTime, it.length?.inMeters) }
                    .sortedBy { it.start },
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Strecke, Abschnitte und Runden für Training ${session.id} konnten nicht gelesen werden", e)
            empty
        }
    }

    /**
     * Alle Tage des Monats, an denen für mindestens einen der übergebenen Datentypen Daten
     * vorliegen. Fehler einzelner Datentypen werden protokolliert und übersprungen, damit der
     * Kalender trotzdem die übrigen Markierungen zeigt.
     */
    suspend fun daysWithData(
        metrics: Collection<HealthMetric>,
        month: YearMonth,
        zone: ZoneId = ZoneId.systemDefault(),
    ): Set<LocalDate> = coroutineScope {
        metrics.map { metric ->
            async {
                try {
                    metric.presence.daysWithData(client, month, zone)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Kalenderabfrage für $metric im Monat $month fehlgeschlagen", e)
                    emptySet()
                }
            }
        }.awaitAll().flatten().toSet()
    }

    companion object {
        private const val TAG = "HealthConnectRepo"

        /** Paketname der Health-Connect-App (Android 13). */
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        const val HISTORY_PERMISSION = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

        /** Datentypen, die in der Detailansicht eines Trainings ausgewertet werden. */
        private val DETAIL_METRICS = setOf(
            HealthMetric.HEART_RATE, HealthMetric.DISTANCE, HealthMetric.ACTIVE_CALORIES, HealthMetric.STEPS,
        )

        /** Alle Leseberechtigungen der unterstützten Datentypen. */
        val metricPermissions: Set<String> get() = HealthMetric.entries.map { it.readPermission }.toSet()
    }
}
