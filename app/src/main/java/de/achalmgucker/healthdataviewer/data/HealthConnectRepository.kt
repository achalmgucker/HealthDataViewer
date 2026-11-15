package de.achalmgucker.healthdataviewer.data

import android.content.Context
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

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

    companion object {
        /** Paketname der Health-Connect-App (Android 13). */
        const val PROVIDER_PACKAGE = "com.google.android.apps.healthdata"

        const val HISTORY_PERMISSION = HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

        /** Alle Leseberechtigungen der unterstützten Datentypen. */
        val metricPermissions: Set<String> get() = HealthMetric.entries.map { it.readPermission }.toSet()
    }
}
