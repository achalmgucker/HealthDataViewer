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

/** Availability of Health Connect on the device. */
enum class Availability {
    /** Health Connect can be used. */
    AVAILABLE,

    /** Android 13: the Health Connect app is missing or needs an update. */
    NEEDS_INSTALL_OR_UPDATE,

    /** The device does not support Health Connect. */
    UNAVAILABLE,
}

/** Result of a query: the data read and the data types whose permission was revoked. */
data class DayReadResult(
    val data: List<MetricData>,
    val deniedMetrics: Set<HealthMetric>,
)

/**
 * Encapsulates all (read-only) access to Health Connect.
 */
class HealthConnectRepository(private val context: Context) {

    private val client: HealthConnectClient by lazy { HealthConnectClient.getOrCreate(context) }

    fun availability(): Availability = when (HealthConnectClient.getSdkStatus(context, PROVIDER_PACKAGE)) {
        HealthConnectClient.SDK_AVAILABLE -> Availability.AVAILABLE
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Availability.NEEDS_INSTALL_OR_UPDATE
        else -> Availability.UNAVAILABLE
    }

    suspend fun grantedPermissions(): Set<String> = client.permissionController.getGrantedPermissions()

    /** Whether the installed Health Connect version supports reading older data. */
    fun isHistoryFeatureAvailable(): Boolean =
        client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_HISTORY) ==
            HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    /** Reads the data of all given data types for one day (in parallel). */
    suspend fun readDay(metrics: Collection<HealthMetric>, day: DayRange): DayReadResult = coroutineScope {
        val results = metrics.map { metric ->
            async {
                try {
                    metric to metric.reader.read(client, metric, day)
                } catch (_: SecurityException) {
                    // The permission has been revoked in the meantime.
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
     * Reads the data for the detail view of a workout: heart rate samples as well as distance,
     * active calories and steps during the workout. Health Connect merges data from several
     * sources (e.g. watch and phone) according to the configured priority. Data types without
     * permission are skipped and reported in [ExerciseDetails.missingMetrics].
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

    /** What a workout itself contains: GPS route, segments and laps. */
    private data class SessionParts(
        val route: RouteState,
        val segments: List<ExerciseSegmentInfo>,
        val laps: List<ExerciseLapInfo>,
    )

    /**
     * Reads the workout again to get its route, segments and laps. Health Connect only releases
     * routes of other apps if `READ_EXERCISE_ROUTES` is granted or the user consents per
     * workout; otherwise [RouteState.ConsentRequired]. Errors do not abort the detail view.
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
            Log.w(TAG, "Could not read route, segments and laps of workout ${session.id}", e)
            empty
        }
    }

    /**
     * All days of the month with data for at least one of the given data types. Errors of
     * individual data types are logged and skipped so that the calendar still shows the
     * remaining markers.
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
                    Log.w(TAG, "Calendar query for $metric in month $month failed", e)
                    emptySet()
                }
            }
        }.awaitAll().flatten().toSet()
    }

    companion object {
        private const val TAG = "HealthConnectRepo"

        /** Package name of the Health Connect app (Android 13). */
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        const val HISTORY_PERMISSION = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

        /** Data types evaluated in the detail view of a workout. */
        private val DETAIL_METRICS = setOf(
            HealthMetric.HEART_RATE, HealthMetric.DISTANCE, HealthMetric.ACTIVE_CALORIES, HealthMetric.STEPS,
        )

        /** All read permissions of the supported data types. */
        val metricPermissions: Set<String> get() = HealthMetric.entries.map { it.readPermission }.toSet()
    }
}
