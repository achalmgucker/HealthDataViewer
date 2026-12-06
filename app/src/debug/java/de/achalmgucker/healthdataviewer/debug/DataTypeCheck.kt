package de.achalmgucker.healthdataviewer.debug

import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import kotlinx.coroutines.CancellationException
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Ergebnis der Prüfung eines Datentyps. */
sealed interface TypeStatus {
    /** Die installierte Health-Connect-Version kennt den Typ nicht. */
    data object Unsupported : TypeStatus

    /** Die Leseberechtigung fehlt. */
    data object NoPermission : TypeStatus

    data class Failed(val message: String) : TypeStatus

    /**
     * Zeitraum aus dem ältesten und neuesten Eintrag; Anzahl, Quellen, Geräte und Details aus den
     * neuesten Einträgen (höchstens [MAX_PAGES] Seiten) sowie dem ältesten Eintrag.
     *
     * @property capped `true`, wenn nach [MAX_PAGES] Seiten abgebrochen wurde ([count] ist dann
     *   eine Untergrenze).
     * @property sources Anzahl Records je schreibender App (Paketname).
     * @property devices Geräte aus den Metadaten, z. B. „OnePlus Watch 2“.
     */
    data class Found(
        val count: Int,
        val capped: Boolean,
        val first: LocalDate?,
        val last: LocalDate?,
        val sources: Map<String, Int>,
        val devices: Set<String>,
        val details: List<String>,
    ) : TypeStatus
}

data class TypeResult(val dataType: DataType<out Record>, val status: TypeStatus)

/** Höchstens so viele Seiten (je bis zu 1000 Records) werden pro Datentyp gelesen. */
private const val MAX_PAGES = 5

/** Prüft, welche Datentypen Health Connect auf diesem Gerät enthält (ausschließlich lesend). */
class DataTypeCheck(private val client: HealthConnectClient) {

    fun isSupported(dataType: DataType<*>): Boolean = dataType.feature == null ||
        client.features.getFeatureStatus(dataType.feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    /** Leseberechtigungen aller Typen, die die installierte Health-Connect-Version kennt. */
    fun permissions(): Set<String> = DataTypeCatalog.all
        .filter { isSupported(it) }
        .map { HealthPermission.getReadPermission(it.type) }
        .toSet() + HealthPermission.PERMISSION_READ_HEALTH_DATA_HISTORY

    suspend fun check(dataType: DataType<out Record>, granted: Set<String>): TypeResult {
        val status = when {
            !isSupported(dataType) -> TypeStatus.Unsupported
            HealthPermission.getReadPermission(dataType.type) !in granted -> TypeStatus.NoPermission
            else -> try {
                read(dataType)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                TypeStatus.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
        return TypeResult(dataType, status)
    }

    private suspend fun <T : Record> read(dataType: DataType<T>): TypeStatus.Found {
        val zone = ZoneId.systemDefault()
        fun dateOf(record: Record): LocalDate? = timeOf(record)?.atZone(zone)?.toLocalDate()

        // Ältester und neuester Eintrag einzeln, damit der Zeitraum auch bei sehr vielen Daten stimmt.
        val oldest = page(dataType, ascending = true, pageSize = 1, pageToken = null).records.firstOrNull()
        val records = mutableListOf<T>()
        var pageToken: String? = null
        var pages = 0
        do {
            val response = page(dataType, ascending = false, pageSize = 1000, pageToken = pageToken)
            records += response.records
            pageToken = response.pageToken
            pages++
        } while (!pageToken.isNullOrEmpty() && pages < MAX_PAGES)

        val withOldest = if (oldest != null && records.none { it.metadata.id == oldest.metadata.id }) {
            records + oldest
        } else {
            records
        }
        return TypeStatus.Found(
            count = records.size,
            capped = !pageToken.isNullOrEmpty(),
            first = oldest?.let(::dateOf),
            last = records.firstOrNull()?.let(::dateOf),
            sources = withOldest.groupingBy { it.metadata.dataOrigin.packageName }.eachCount(),
            devices = withOldest.mapNotNull { r ->
                r.metadata.device?.let { listOfNotNull(it.manufacturer, it.model).joinToString(" ") }
            }.filter { it.isNotBlank() }.toSet(),
            details = if (records.isEmpty()) emptyList() else dataType.details?.invoke(records).orEmpty(),
        )
    }

    private suspend fun <T : Record> page(
        dataType: DataType<T>,
        ascending: Boolean,
        pageSize: Int,
        pageToken: String?,
    ) = client.readRecords(
        ReadRecordsRequest(
            recordType = dataType.type,
            timeRangeFilter = TimeRangeFilter.between(Instant.parse("2000-01-01T00:00:00Z"), Instant.now()),
            ascendingOrder = ascending,
            pageSize = pageSize,
            pageToken = pageToken,
        )
    )

    /**
     * Zeitpunkt bzw. Beginn eines Records. Die gemeinsamen Schnittstellen dafür sind in Health
     * Connect intern, daher hier über die öffentlichen Getter der einzelnen Record-Klassen.
     */
    private fun timeOf(record: Record): Instant? {
        val getter = record.javaClass.methods.firstOrNull { it.name == "getTime" || it.name == "getStartTime" }
        return getter?.invoke(record) as? Instant
    }
}
