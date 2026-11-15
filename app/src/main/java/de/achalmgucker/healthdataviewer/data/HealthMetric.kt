package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.WeightRecord
import de.achalmgucker.healthdataviewer.R
import kotlin.reflect.KClass

/**
 * Zentrale Liste aller unterstützten Datentypen.
 *
 * Um einen weiteren Datentyp zu ergänzen:
 * 1. hier einen Eintrag mit Anzeigename, Einheit, Record-Typ und Lesefunktion anlegen,
 * 2. die passende `READ_*`-Berechtigung im AndroidManifest deklarieren.
 *
 * @property decimals Anzahl der Nachkommastellen für die Anzeige.
 */
enum class HealthMetric(
    @StringRes val labelRes: Int,
    @StringRes val unitRes: Int,
    val recordType: KClass<out Record>,
    val decimals: Int,
    val reader: MetricReader,
) {
    STEPS(
        R.string.metric_steps, R.string.unit_steps, StepsRecord::class, 0,
        MetricReaders.cumulative(StepsRecord.COUNT_TOTAL) { it.toDouble() },
    ),
    HEART_RATE(
        R.string.metric_heart_rate, R.string.unit_bpm, HeartRateRecord::class, 0,
        MetricReaders.heartRate,
    ),
    RESTING_HEART_RATE(
        R.string.metric_resting_heart_rate, R.string.unit_bpm, RestingHeartRateRecord::class, 0,
        MetricReaders.instantSamples(RestingHeartRateRecord::class, { it.time }) { it.beatsPerMinute.toDouble() },
    ),
    WEIGHT(
        R.string.metric_weight, R.string.unit_kg, WeightRecord::class, 1,
        MetricReaders.instantSamples(WeightRecord::class, { it.time }) { it.weight.inKilograms },
    ),
    BLOOD_PRESSURE(
        R.string.metric_blood_pressure, R.string.unit_mmhg, BloodPressureRecord::class, 0,
        MetricReaders.bloodPressure,
    ),
    OXYGEN_SATURATION(
        R.string.metric_oxygen_saturation, R.string.unit_percent, OxygenSaturationRecord::class, 0,
        MetricReaders.instantSamples(OxygenSaturationRecord::class, { it.time }) { it.percentage.value },
    ),
    DISTANCE(
        R.string.metric_distance, R.string.unit_km, DistanceRecord::class, 2,
        MetricReaders.cumulative(DistanceRecord.DISTANCE_TOTAL) { it.inKilometers },
    ),
    ACTIVE_CALORIES(
        R.string.metric_active_calories, R.string.unit_kcal, ActiveCaloriesBurnedRecord::class, 0,
        MetricReaders.cumulative(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) { it.inKilocalories },
    ),
    SLEEP(
        R.string.metric_sleep, R.string.unit_none, SleepSessionRecord::class, 0,
        MetricReaders.sleep,
    );

    /** Die Health-Connect-Leseberechtigung dieses Datentyps. */
    val readPermission: String get() = HealthPermission.getReadPermission(recordType)
}
