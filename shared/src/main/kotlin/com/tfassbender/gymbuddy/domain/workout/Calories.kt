package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.Sex
import kotlin.math.roundToInt

/**
 * A rough estimate of the burned calories (data-model.md §7 "Calories"), split into two parts:
 * - active: what the training itself costs, per done set. Breaks do not count, however long they are:
 *   the same sets burn nearly the same with short and with long rests.
 * - resting: what the body would have burned anyway during the training time.
 *
 * The MET values (1 MET = sitting quietly = 1 kcal per kg and hour) are from the 2024 Compendium of
 * Physical Activities, pacompendium.com.
 */
object Calories {
    /** "Resistance training, multiple exercises, 8-15 reps", rests included. */
    private const val STRENGTH_MET = 3.5
    /** "Calisthenics (e.g. curl ups, plank), light effort". */
    private const val TIMED_MET = 2.8
    /** A set with its usual rest. Fixed, because the measured time also has unplanned breaks. */
    private const val SET_MINUTES = 2.0

    /** Without a treadmill speed: walking. */
    private const val DEFAULT_TREADMILL_KMH = 5.0
    /** From here on, a treadmill is used for running. */
    private const val RUNNING_KMH = 8.0

    /** km/h to MET on a flat treadmill: walking, then running. Values in between are interpolated. */
    private val TREADMILL_METS = listOf(
        1.6 to 2.3, 3.5 to 3.0, 4.4 to 3.5, 5.2 to 3.8, 6.0 to 4.8, 6.8 to 5.8, 7.6 to 6.8,
        8.2 to 8.5, 9.9 to 9.3, 11.3 to 11.0, 12.9 to 12.0, 14.5 to 13.0, 16.1 to 14.8,
    )

    /** Moderate to vigorous effort on the cardio machines of the catalog. */
    private val CARDIO_METS = mapOf(
        "cross_trainer" to 5.0..9.0,
        "exercise_bike" to 5.0..8.0,
        "recumbent_bike" to 5.0..8.0,
        "rowing_machine" to 5.0..7.3,
        "stair_climber" to 9.3..9.3,
    )
    private val OTHER_CARDIO_METS = 5.0..8.0

    /** Active kcal of one done set. [effort] (0..1) picks the value between moderate and vigorous cardio. */
    fun activeKcal(actual: SetValues, nameKey: String?, weightG: Int, effort: Double): Double {
        val (met, minutes) = when (actual) {
            is SetValues.Strength -> STRENGTH_MET to SET_MINUTES
            is SetValues.Timed -> TIMED_MET to maxOf(SET_MINUTES, actual.durationSec / 60.0)
            is SetValues.Cardio -> {
                val met = if (nameKey == "treadmill") treadmillMet(actual) else (CARDIO_METS[nameKey] ?: OTHER_CARDIO_METS).at(effort)
                met to actual.durationSec / 60.0
            }
        }
        // 1 MET is the resting part, which is counted separately.
        return (met - 1) * weightG / 1000.0 * minutes / 60
    }

    /**
     * How hard cardio was, from the average heart rate: 0 at 50 % of the estimated maximum or below,
     * 1 at 85 % or above. 0 (moderate) if the heart rate or the [age] is unknown.
     */
    fun effort(heartRate: List<HeartRateSample>, age: Int?): Double {
        if (heartRate.isEmpty() || age == null) return 0.0
        val maximum = 208 - 0.7 * age
        return ((heartRate.map { it.bpm }.average() / maximum - 0.5) / 0.35).coerceIn(0.0, 1.0)
    }

    /**
     * Resting kcal in [minutes]: Mifflin-St Jeor if height, age and sex are known, otherwise 1 kcal per
     * kg and hour. Null without a weight.
     */
    fun restingKcal(body: BodyData, age: Int?, minutes: Double): Double? {
        val kg = (body.weightG ?: return null) / 1000.0
        val height = body.heightCm
        val sex = body.sex
        val perDay = if (height == null || age == null || sex == null) {
            kg * 24
        } else {
            10 * kg + 6.25 * height - 5 * age + if (sex == Sex.MALE) 5 else -161
        }
        return perDay / (24 * 60) * minutes
    }

    private fun treadmillMet(actual: SetValues.Cardio): Double {
        val measured = actual.distanceM?.takeIf { actual.durationSec > 0 }?.let { it * 3.6 / actual.durationSec }
        val kmh = actual.speedKmh ?: measured ?: DEFAULT_TREADMILL_KMH
        // The ACSM equations' share of the incline: speed in m/min x grade x 1.8 (walking) or 0.9 (running) ml O2.
        val incline = kmh * 1000 / 60 * (actual.inclinePercent ?: 0.0) / 100 * (if (kmh < RUNNING_KMH) 1.8 else 0.9) / 3.5
        return flatTreadmillMet(kmh) + incline
    }

    private fun flatTreadmillMet(kmh: Double): Double {
        val above = TREADMILL_METS.indexOfFirst { it.first >= kmh }
        if (above == 0) return TREADMILL_METS.first().second
        if (above < 0) return TREADMILL_METS.last().second
        val (fromKmh, fromMet) = TREADMILL_METS[above - 1]
        val (toKmh, toMet) = TREADMILL_METS[above]
        return fromMet + (toMet - fromMet) * (kmh - fromKmh) / (toKmh - fromKmh)
    }

    private fun ClosedFloatingPointRange<Double>.at(part: Double) = start + (endInclusive - start) * part
}

/** The active calories of one exercise in a workout. */
data class ExerciseCalories(val exerciseId: String, val activeKcal: Double, val setsDone: Int)

/** A workout's calories for display, derived from the stored values per set. */
data class CalorieSummary(
    val activeKcal: Int,
    val restingKcal: Int,
    /** Only exercises with done sets, the most calories first. */
    val exercises: List<ExerciseCalories>,
) {
    /** The sum of the two rounded parts, so the numbers on the screen add up. */
    val totalKcal: Int get() = activeKcal + restingKcal

    companion object {
        /** Null if the workout has no estimate (done before this feature, or without a body weight). */
        fun of(session: Session): CalorieSummary? {
            val resting = session.restingKcal ?: return null
            val exercises = session.exercises.groupBy { it.exerciseId }.map { (exerciseId, parts) ->
                val done = parts.flatMap { it.sets }.filter { it.actual != null }
                ExerciseCalories(exerciseId, done.sumOf { it.activeKcal ?: 0.0 }, done.size)
            }
            return CalorieSummary(
                activeKcal = exercises.sumOf { it.activeKcal }.roundToInt(),
                restingKcal = resting.roundToInt(),
                exercises = exercises.filter { it.setsDone > 0 }.sortedByDescending { it.activeKcal },
            )
        }
    }
}
