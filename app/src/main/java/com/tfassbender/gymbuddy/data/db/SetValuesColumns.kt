package com.tfassbender.gymbuddy.data.db

import com.tfassbender.gymbuddy.domain.SetValues

/**
 * Flat, nullable columns for [SetValues], embedded with a prefix (`target_`, `actual_`).
 * Flat instead of JSON so history can be queried for progress charts.
 */
data class SetValuesColumns(
    val kind: SetValuesKind,
    val weightG: Int? = null,
    val reps: Int? = null,
    val durationSec: Int? = null,
    val speedKmh: Double? = null,
    val inclinePercent: Double? = null,
    val distanceM: Int? = null,
) {
    fun toDomain(): SetValues = when (kind) {
        SetValuesKind.STRENGTH -> SetValues.Strength(weightG = requireNotNull(weightG), reps = requireNotNull(reps))
        SetValuesKind.TIMED -> SetValues.Timed(durationSec = requireNotNull(durationSec))
        SetValuesKind.CARDIO -> SetValues.Cardio(
            durationSec = requireNotNull(durationSec),
            speedKmh = speedKmh,
            inclinePercent = inclinePercent,
            distanceM = distanceM,
        )
    }

    companion object {
        fun of(values: SetValues): SetValuesColumns = when (values) {
            is SetValues.Strength -> SetValuesColumns(SetValuesKind.STRENGTH, weightG = values.weightG, reps = values.reps)
            is SetValues.Timed -> SetValuesColumns(SetValuesKind.TIMED, durationSec = values.durationSec)
            is SetValues.Cardio -> SetValuesColumns(
                SetValuesKind.CARDIO,
                durationSec = values.durationSec,
                speedKmh = values.speedKmh,
                inclinePercent = values.inclinePercent,
                distanceM = values.distanceM,
            )
        }
    }
}

enum class SetValuesKind { STRENGTH, TIMED, CARDIO }
