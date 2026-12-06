package de.achalmgucker.healthdataviewer.debug

import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.feature.ExperimentalMindfulnessSessionApi
import androidx.health.connect.client.records.ActiveCaloriesBurnedRecord
import androidx.health.connect.client.records.BasalBodyTemperatureRecord
import androidx.health.connect.client.records.BasalMetabolicRateRecord
import androidx.health.connect.client.records.BloodGlucoseRecord
import androidx.health.connect.client.records.BloodPressureRecord
import androidx.health.connect.client.records.BodyFatRecord
import androidx.health.connect.client.records.BodyTemperatureRecord
import androidx.health.connect.client.records.BodyWaterMassRecord
import androidx.health.connect.client.records.BoneMassRecord
import androidx.health.connect.client.records.CervicalMucusRecord
import androidx.health.connect.client.records.CyclingPedalingCadenceRecord
import androidx.health.connect.client.records.DistanceRecord
import androidx.health.connect.client.records.ElevationGainedRecord
import androidx.health.connect.client.records.ExerciseRouteResult
import androidx.health.connect.client.records.ExerciseSessionRecord
import androidx.health.connect.client.records.FloorsClimbedRecord
import androidx.health.connect.client.records.HeartRateRecord
import androidx.health.connect.client.records.HeartRateVariabilityRmssdRecord
import androidx.health.connect.client.records.HeightRecord
import androidx.health.connect.client.records.HydrationRecord
import androidx.health.connect.client.records.IntermenstrualBleedingRecord
import androidx.health.connect.client.records.LeanBodyMassRecord
import androidx.health.connect.client.records.MenstruationFlowRecord
import androidx.health.connect.client.records.MenstruationPeriodRecord
import androidx.health.connect.client.records.MindfulnessSessionRecord
import androidx.health.connect.client.records.NutritionRecord
import androidx.health.connect.client.records.OvulationTestRecord
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.PlannedExerciseSessionRecord
import androidx.health.connect.client.records.PowerRecord
import androidx.health.connect.client.records.Record
import androidx.health.connect.client.records.RespiratoryRateRecord
import androidx.health.connect.client.records.RestingHeartRateRecord
import androidx.health.connect.client.records.SexualActivityRecord
import androidx.health.connect.client.records.SkinTemperatureRecord
import androidx.health.connect.client.records.SleepSessionRecord
import androidx.health.connect.client.records.SpeedRecord
import androidx.health.connect.client.records.StepsCadenceRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.records.TotalCaloriesBurnedRecord
import androidx.health.connect.client.records.Vo2MaxRecord
import androidx.health.connect.client.records.WeightRecord
import androidx.health.connect.client.records.WheelchairPushesRecord
import kotlin.reflect.KClass

/** Gruppe eines Datentyps in der Übersicht. */
enum class TypeGroup(val label: String) {
    USED("Bereits in der App"),
    VITALS("Vitalwerte"),
    BODY("Körper"),
    ACTIVITY("Aktivität"),
    NUTRITION("Ernährung"),
    OTHER("Sonstiges"),
    CYCLE("Zyklus"),
}

/**
 * Ein Datentyp für die Prüfung.
 *
 * @property feature Benötigtes `HealthConnectFeatures.FEATURE_*`, falls der Typ nicht in jeder
 *   Health-Connect-Version vorhanden ist.
 * @property details Zählt Unterstrukturen der Records, z. B. Schlafphasen oder Trainingsabschnitte.
 */
class DataType<T : Record>(
    val name: String,
    val group: TypeGroup,
    val type: KClass<T>,
    val feature: Int? = null,
    val details: ((List<T>) -> List<String>)? = null,
)

/** Anzahl der Records, die [predicate] erfüllen, als Zeile „label: n von m“. */
private fun <T> List<T>.countLine(label: String, predicate: (T) -> Boolean): String =
    "$label: ${count(predicate)} von $size"

@OptIn(ExperimentalMindfulnessSessionApi::class)
object DataTypeCatalog {

    val all: List<DataType<out Record>> = listOf(
        // Bereits genutzt: hier interessieren vor allem Unterstrukturen.
        DataType("Schritte", TypeGroup.USED, StepsRecord::class),
        DataType("Herzfrequenz", TypeGroup.USED, HeartRateRecord::class) { r ->
            listOf("Einzelwerte insgesamt: ${r.sumOf { it.samples.size }}")
        },
        DataType("Ruhepuls", TypeGroup.USED, RestingHeartRateRecord::class),
        DataType("Gewicht", TypeGroup.USED, WeightRecord::class),
        DataType("Blutdruck", TypeGroup.USED, BloodPressureRecord::class) { r ->
            listOf(
                r.countLine("mit Körperhaltung") { it.bodyPosition != BloodPressureRecord.BODY_POSITION_UNKNOWN },
                r.countLine("mit Messort") {
                    it.measurementLocation != BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN
                },
            )
        },
        DataType("Sauerstoffsättigung", TypeGroup.USED, OxygenSaturationRecord::class),
        DataType("Distanz", TypeGroup.USED, DistanceRecord::class),
        DataType("Aktive Kalorien", TypeGroup.USED, ActiveCaloriesBurnedRecord::class),
        DataType("Schlaf", TypeGroup.USED, SleepSessionRecord::class) { r ->
            listOf(
                r.countLine("mit Schlafphasen") { it.stages.isNotEmpty() },
                r.countLine("mit Titel oder Notiz") { it.title != null || it.notes != null },
            )
        },
        DataType("Training", TypeGroup.USED, ExerciseSessionRecord::class) { r ->
            listOf(
                r.countLine("mit Abschnitten (Sätze/Übungen)") { it.segments.isNotEmpty() },
                r.countLine("mit Runden") { it.laps.isNotEmpty() },
                r.countLine("mit Notiz") { it.notes != null },
                r.countLine("mit GPS-Strecke") { it.exerciseRouteResult is ExerciseRouteResult.Data },
                r.countLine("mit Trainingsplan") { it.plannedExerciseSessionId != null },
            )
        },

        DataType("Herzfrequenzvariabilität", TypeGroup.VITALS, HeartRateVariabilityRmssdRecord::class),
        DataType("Atemfrequenz", TypeGroup.VITALS, RespiratoryRateRecord::class),
        DataType("Körpertemperatur", TypeGroup.VITALS, BodyTemperatureRecord::class),
        DataType(
            "Hauttemperatur", TypeGroup.VITALS, SkinTemperatureRecord::class,
            feature = HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE,
        ),
        DataType("Basaltemperatur", TypeGroup.VITALS, BasalBodyTemperatureRecord::class),
        DataType("Blutzucker", TypeGroup.VITALS, BloodGlucoseRecord::class) { r ->
            listOf(r.countLine("mit Bezug zur Mahlzeit") { it.relationToMeal != BloodGlucoseRecord.RELATION_TO_MEAL_UNKNOWN })
        },
        DataType("VO2max", TypeGroup.VITALS, Vo2MaxRecord::class),

        DataType("Größe", TypeGroup.BODY, HeightRecord::class),
        DataType("Körperfett", TypeGroup.BODY, BodyFatRecord::class),
        DataType("Magermasse", TypeGroup.BODY, LeanBodyMassRecord::class),
        DataType("Knochenmasse", TypeGroup.BODY, BoneMassRecord::class),
        DataType("Körperwasser", TypeGroup.BODY, BodyWaterMassRecord::class),
        DataType("Grundumsatz", TypeGroup.BODY, BasalMetabolicRateRecord::class),

        DataType("Gesamtkalorien", TypeGroup.ACTIVITY, TotalCaloriesBurnedRecord::class),
        DataType("Etagen", TypeGroup.ACTIVITY, FloorsClimbedRecord::class),
        DataType("Höhenmeter", TypeGroup.ACTIVITY, ElevationGainedRecord::class),
        DataType("Geschwindigkeit", TypeGroup.ACTIVITY, SpeedRecord::class),
        DataType("Leistung", TypeGroup.ACTIVITY, PowerRecord::class),
        DataType("Schrittfrequenz", TypeGroup.ACTIVITY, StepsCadenceRecord::class),
        DataType("Trittfrequenz (Rad)", TypeGroup.ACTIVITY, CyclingPedalingCadenceRecord::class),
        DataType("Rollstuhl-Schübe", TypeGroup.ACTIVITY, WheelchairPushesRecord::class),
        DataType(
            "Trainingspläne", TypeGroup.ACTIVITY, PlannedExerciseSessionRecord::class,
            feature = HealthConnectFeatures.FEATURE_PLANNED_EXERCISE,
        ),

        DataType("Getrunkene Menge", TypeGroup.NUTRITION, HydrationRecord::class),
        DataType("Mahlzeiten", TypeGroup.NUTRITION, NutritionRecord::class) { r ->
            listOf(
                r.countLine("mit Energie") { it.energy != null },
                r.countLine("mit Name") { it.name != null },
            )
        },

        DataType(
            "Achtsamkeit", TypeGroup.OTHER, MindfulnessSessionRecord::class,
            feature = HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION,
        ),
        DataType("Sexuelle Aktivität", TypeGroup.OTHER, SexualActivityRecord::class),

        DataType("Menstruation (Stärke)", TypeGroup.CYCLE, MenstruationFlowRecord::class),
        DataType("Menstruation (Zeitraum)", TypeGroup.CYCLE, MenstruationPeriodRecord::class),
        DataType("Zwischenblutung", TypeGroup.CYCLE, IntermenstrualBleedingRecord::class),
        DataType("Ovulationstest", TypeGroup.CYCLE, OvulationTestRecord::class),
        DataType("Zervixschleim", TypeGroup.CYCLE, CervicalMucusRecord::class),
    )
}
