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

/**
 * Group of a data type in the overview.
 *
 * This debug-only tool is developer-facing and never shipped, so its texts are English only and
 * not string resources.
 */
enum class TypeGroup(val label: String) {
    USED("Already in the app"),
    VITALS("Vitals"),
    BODY("Body"),
    ACTIVITY("Activity"),
    NUTRITION("Nutrition"),
    OTHER("Other"),
    CYCLE("Cycle"),
}

/**
 * A data type to check.
 *
 * @property feature Required `HealthConnectFeatures.FEATURE_*` if the type is not available in
 *   every Health Connect version.
 * @property details Counts substructures of the records, e.g. sleep stages or workout segments.
 */
class DataType<T : Record>(
    val name: String,
    val group: TypeGroup,
    val type: KClass<T>,
    val feature: Int? = null,
    val details: ((List<T>) -> List<String>)? = null,
)

/** Number of records matching [predicate] as a line "label: n of m". */
private fun <T> List<T>.countLine(label: String, predicate: (T) -> Boolean): String =
    "$label: ${count(predicate)} of $size"

@OptIn(ExperimentalMindfulnessSessionApi::class)
object DataTypeCatalog {

    val all: List<DataType<out Record>> = listOf(
        // Already used: substructures are of most interest here.
        DataType("Steps", TypeGroup.USED, StepsRecord::class),
        DataType("Heart rate", TypeGroup.USED, HeartRateRecord::class) { r ->
            listOf("Individual samples in total: ${r.sumOf { it.samples.size }}")
        },
        DataType("Resting heart rate", TypeGroup.USED, RestingHeartRateRecord::class),
        DataType("Weight", TypeGroup.USED, WeightRecord::class),
        DataType("Blood pressure", TypeGroup.USED, BloodPressureRecord::class) { r ->
            listOf(
                r.countLine("with body position") { it.bodyPosition != BloodPressureRecord.BODY_POSITION_UNKNOWN },
                r.countLine("with measurement location") {
                    it.measurementLocation != BloodPressureRecord.MEASUREMENT_LOCATION_UNKNOWN
                },
            )
        },
        DataType("Oxygen saturation", TypeGroup.USED, OxygenSaturationRecord::class),
        DataType("Respiratory rate", TypeGroup.USED, RespiratoryRateRecord::class),
        DataType("Distance", TypeGroup.USED, DistanceRecord::class),
        DataType("Active calories", TypeGroup.USED, ActiveCaloriesBurnedRecord::class),
        DataType("Sleep", TypeGroup.USED, SleepSessionRecord::class) { r ->
            listOf(
                r.countLine("with sleep stages") { it.stages.isNotEmpty() },
                r.countLine("with title or notes") { it.title != null || it.notes != null },
            )
        },
        DataType("Workout", TypeGroup.USED, ExerciseSessionRecord::class) { r ->
            listOf(
                r.countLine("with segments (sets/exercises)") { it.segments.isNotEmpty() },
                r.countLine("with laps") { it.laps.isNotEmpty() },
                r.countLine("with notes") { it.notes != null },
                r.countLine("with GPS route") { it.exerciseRouteResult is ExerciseRouteResult.Data },
                r.countLine("with training plan") { it.plannedExerciseSessionId != null },
                "Segment types (type=count): " + r.flatMap { it.segments }
                    .groupingBy { it.segmentType }.eachCount().toSortedMap(),
                "Repetitions per segment type (type: min–max, avg): " + r.flatMap { it.segments }
                    .groupBy { it.segmentType }
                    .mapValues { (_, l) ->
                        "${l.minOf { it.repetitions }}–${l.maxOf { it.repetitions }}, avg ${l.map { it.repetitions }.average().toInt()}"
                    }
                    .toSortedMap(),
                "Segment duration per type (type: min–max s): " + r.flatMap { it.segments }
                    .groupBy { it.segmentType }
                    .mapValues { (_, l) ->
                        val secs = l.map { java.time.Duration.between(it.startTime, it.endTime).seconds }
                        "${secs.min()}–${secs.max()}"
                    }
                    .toSortedMap(),
                "Segments directly adjacent: " + r.count { rec ->
                    rec.segments.size > 1 && rec.segments.sortedBy { it.startTime }.zipWithNext().all { (a, b) -> a.endTime == b.startTime }
                } + " of " + r.count { it.segments.size > 1 },
                "Segments with repetitions: " + r.flatMap { it.segments }.count { it.repetitions > 0 } +
                    " of " + r.sumOf { it.segments.size },
                "Segments per workout (exercise type: min–max): " + r.filter { it.segments.isNotEmpty() }
                    .groupBy { it.exerciseType }
                    .mapValues { (_, l) -> "${l.minOf { it.segments.size }}–${l.maxOf { it.segments.size }}" }
                    .toSortedMap(),
                "Laps with length: " + r.flatMap { it.laps }.count { it.length != null } +
                    " of " + r.sumOf { it.laps.size },
                "Laps per workout (exercise type: min–max): " + r.filter { it.laps.isNotEmpty() }
                    .groupBy { it.exerciseType }
                    .mapValues { (_, l) -> "${l.minOf { it.laps.size }}–${l.maxOf { it.laps.size }}" }
                    .toSortedMap(),
                "Sources with segments: " + r.filter { it.segments.isNotEmpty() }
                    .groupingBy { it.metadata.dataOrigin.packageName }.eachCount(),
                "Sources with laps: " + r.filter { it.laps.isNotEmpty() }
                    .groupingBy { it.metadata.dataOrigin.packageName }.eachCount(),
                "Examples with segments (start, exercise type, count): " + r.filter { it.segments.isNotEmpty() }
                    .sortedByDescending { it.startTime }.take(6)
                    .map { "${it.startTime} ${it.exerciseType} ${it.segments.size}" },
                "Examples with laps (start, exercise type, count): " + r.filter { it.laps.isNotEmpty() }
                    .sortedByDescending { it.startTime }.take(4)
                    .map { "${it.startTime} ${it.exerciseType} ${it.laps.size}" },
            )
        },

        DataType("Heart rate variability", TypeGroup.VITALS, HeartRateVariabilityRmssdRecord::class),
        DataType("Body temperature", TypeGroup.VITALS, BodyTemperatureRecord::class),
        DataType(
            "Skin temperature", TypeGroup.VITALS, SkinTemperatureRecord::class,
            feature = HealthConnectFeatures.FEATURE_SKIN_TEMPERATURE,
        ),
        DataType("Basal body temperature", TypeGroup.VITALS, BasalBodyTemperatureRecord::class),
        DataType("Blood glucose", TypeGroup.VITALS, BloodGlucoseRecord::class) { r ->
            listOf(r.countLine("with relation to meal") { it.relationToMeal != BloodGlucoseRecord.RELATION_TO_MEAL_UNKNOWN })
        },
        DataType("VO2 max", TypeGroup.VITALS, Vo2MaxRecord::class),

        DataType("Height", TypeGroup.BODY, HeightRecord::class),
        DataType("Body fat", TypeGroup.BODY, BodyFatRecord::class),
        DataType("Lean body mass", TypeGroup.BODY, LeanBodyMassRecord::class),
        DataType("Bone mass", TypeGroup.BODY, BoneMassRecord::class),
        DataType("Body water mass", TypeGroup.BODY, BodyWaterMassRecord::class),
        DataType("Basal metabolic rate", TypeGroup.BODY, BasalMetabolicRateRecord::class),

        DataType("Total calories", TypeGroup.ACTIVITY, TotalCaloriesBurnedRecord::class),
        DataType("Floors climbed", TypeGroup.ACTIVITY, FloorsClimbedRecord::class),
        DataType("Elevation gained", TypeGroup.ACTIVITY, ElevationGainedRecord::class),
        DataType("Speed", TypeGroup.ACTIVITY, SpeedRecord::class),
        DataType("Power", TypeGroup.ACTIVITY, PowerRecord::class),
        DataType("Steps cadence", TypeGroup.ACTIVITY, StepsCadenceRecord::class),
        DataType("Cycling pedaling cadence", TypeGroup.ACTIVITY, CyclingPedalingCadenceRecord::class),
        DataType("Wheelchair pushes", TypeGroup.ACTIVITY, WheelchairPushesRecord::class),
        DataType(
            "Training plans", TypeGroup.ACTIVITY, PlannedExerciseSessionRecord::class,
            feature = HealthConnectFeatures.FEATURE_PLANNED_EXERCISE,
        ),

        DataType("Hydration", TypeGroup.NUTRITION, HydrationRecord::class),
        DataType("Nutrition", TypeGroup.NUTRITION, NutritionRecord::class) { r ->
            listOf(
                r.countLine("with energy") { it.energy != null },
                r.countLine("with name") { it.name != null },
            )
        },

        DataType(
            "Mindfulness", TypeGroup.OTHER, MindfulnessSessionRecord::class,
            feature = HealthConnectFeatures.FEATURE_MINDFULNESS_SESSION,
        ),
        DataType("Sexual activity", TypeGroup.OTHER, SexualActivityRecord::class),

        DataType("Menstruation (flow)", TypeGroup.CYCLE, MenstruationFlowRecord::class),
        DataType("Menstruation (period)", TypeGroup.CYCLE, MenstruationPeriodRecord::class),
        DataType("Intermenstrual bleeding", TypeGroup.CYCLE, IntermenstrualBleedingRecord::class),
        DataType("Ovulation test", TypeGroup.CYCLE, OvulationTestRecord::class),
        DataType("Cervical mucus", TypeGroup.CYCLE, CervicalMucusRecord::class),
    )
}
