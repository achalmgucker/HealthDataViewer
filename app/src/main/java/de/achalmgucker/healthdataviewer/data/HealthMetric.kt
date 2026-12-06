package de.achalmgucker.healthdataviewer.data

import androidx.annotation.StringRes
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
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
 * 1. hier einen Eintrag mit Anzeigename, Einheit, Record-Typ, Lesefunktion und
 *    Kalender-Abfrage (an welchen Tagen gibt es Daten?) anlegen,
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
    val presence: PresenceReader,
) {
    STEPS(
        R.string.metric_steps, R.string.unit_steps, StepsRecord::class, 0,
        MetricReaders.cumulative(StepsRecord.COUNT_TOTAL) { it.toDouble() },
        MetricReaders.presenceByAggregate(StepsRecord.COUNT_TOTAL),
    ),
    HEART_RATE(
        R.string.metric_heart_rate, R.string.unit_bpm, HeartRateRecord::class, 0,
        MetricReaders.heartRate,
        MetricReaders.presenceByAggregate(HeartRateRecord.MEASUREMENTS_COUNT),
    ),
    RESTING_HEART_RATE(
        R.string.metric_resting_heart_rate, R.string.unit_bpm, RestingHeartRateRecord::class, 0,
        MetricReaders.instantSamples(RestingHeartRateRecord::class, { it.time }) { it.beatsPerMinute.toDouble() },
        MetricReaders.presenceByAggregate(RestingHeartRateRecord.BPM_AVG),
    ),
    WEIGHT(
        R.string.metric_weight, R.string.unit_kg, WeightRecord::class, 1,
        MetricReaders.instantSamples(WeightRecord::class, { it.time }) { it.weight.inKilograms },
        MetricReaders.presenceByAggregate(WeightRecord.WEIGHT_AVG),
    ),
    BLOOD_PRESSURE(
        R.string.metric_blood_pressure, R.string.unit_mmhg, BloodPressureRecord::class, 0,
        MetricReaders.bloodPressure,
        MetricReaders.presenceByAggregate(BloodPressureRecord.SYSTOLIC_AVG),
    ),
    OXYGEN_SATURATION(
        R.string.metric_oxygen_saturation, R.string.unit_percent, OxygenSaturationRecord::class, 0,
        MetricReaders.instantSamples(OxygenSaturationRecord::class, { it.time }) { it.percentage.value },
        // Für SpO₂ gibt es kein Aggregat; Messwerte sind aber meist spärlich.
        MetricReaders.presenceByRecords(OxygenSaturationRecord::class) { it.time },
    ),
    RESPIRATORY_RATE(
        R.string.metric_respiratory_rate, R.string.unit_breaths_per_minute, RespiratoryRateRecord::class, 1,
        MetricReaders.instantSamples(RespiratoryRateRecord::class, { it.time }) { it.rate },
        // Für die Atemfrequenz gibt es kein Aggregat.
        MetricReaders.presenceByRecords(RespiratoryRateRecord::class) { it.time },
    ),
    DISTANCE(
        R.string.metric_distance, R.string.unit_km, DistanceRecord::class, 2,
        MetricReaders.cumulative(DistanceRecord.DISTANCE_TOTAL) { it.inKilometers },
        MetricReaders.presenceByAggregate(DistanceRecord.DISTANCE_TOTAL),
    ),
    ACTIVE_CALORIES(
        R.string.metric_active_calories, R.string.unit_kcal, ActiveCaloriesBurnedRecord::class, 0,
        MetricReaders.cumulative(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL) { it.inKilocalories },
        MetricReaders.presenceByAggregate(ActiveCaloriesBurnedRecord.ACTIVE_CALORIES_TOTAL),
    ),
    SLEEP(
        R.string.metric_sleep, R.string.unit_none, SleepSessionRecord::class, 0,
        MetricReaders.sleep,
        // Wie in der Tagesansicht zählt eine Schlafsitzung zu dem Tag, an dem sie endet.
        MetricReaders.presenceByRecords(SleepSessionRecord::class, lookBehind = java.time.Duration.ofDays(1)) {
            it.endTime.minusNanos(1)
        },
    ),
    EXERCISE(
        R.string.metric_exercise, R.string.unit_none, ExerciseSessionRecord::class, 0,
        MetricReaders.exercise,
        // Wie in der Tagesansicht zählt ein Training zu dem Tag, an dem es beginnt. Das Aggregat
        // EXERCISE_DURATION_TOTAL würde ein Training über Mitternacht auf beide Tage verteilen.
        MetricReaders.presenceByRecords(ExerciseSessionRecord::class) { it.startTime },
    );

    /** Die Health-Connect-Leseberechtigung dieses Datentyps. */
    val readPermission: String get() = HealthPermission.getReadPermission(recordType)
}
