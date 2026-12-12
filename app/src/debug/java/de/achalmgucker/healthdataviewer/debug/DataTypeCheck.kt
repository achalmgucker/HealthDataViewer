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

/** Result of checking a data type. */
sealed interface TypeStatus {
    /** The installed Health Connect version does not know the type. */
    data object Unsupported : TypeStatus

    /** The read permission is missing. */
    data object NoPermission : TypeStatus

    data class Failed(val message: String) : TypeStatus

    /**
     * Time span from the oldest and newest record; count, sources, devices and details from the
     * newest records (at most [MAX_PAGES] pages) plus the oldest record.
     *
     * @property capped `true` if reading stopped after [MAX_PAGES] pages ([count] is then a
     *   lower bound).
     * @property sources Number of records per writing app (package name).
     * @property devices Devices from the metadata, e.g. "OnePlus Watch 2".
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

/** At most this many pages (up to 1000 records each) are read per data type. */
private const val MAX_PAGES = 5

/** Checks which data types Health Connect contains on this device (read-only). */
class DataTypeCheck(private val client: HealthConnectClient) {

    fun isSupported(dataType: DataType<*>): Boolean = dataType.feature == null ||
        client.features.getFeatureStatus(dataType.feature) == HealthConnectFeatures.FEATURE_STATUS_AVAILABLE

    /** Read permissions of all types known to the installed Health Connect version. */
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

        // Oldest and newest record separately so that the time span is right even with lots of data.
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
     * Time or start of a record. The common interfaces for this are internal to Health Connect,
     * hence the public getters of the individual record classes are used here.
     */
    private fun timeOf(record: Record): Instant? {
        val getter = record.javaClass.methods.firstOrNull { it.name == "getTime" || it.name == "getStartTime" }
        return getter?.invoke(record) as? Instant
    }
}
