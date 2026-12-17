package com.tfassbender.gymbuddy.domain

import com.tfassbender.gymbuddy.domain.workout.WeightChange
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Number formatting shared by phone and watch. The unit ("kg", "s") is added by the UI's string resources. */
object Formatting {

    /** 32500 g -> "32.5" (English) or "32,5" (German); whole kilograms without decimals: "30". */
    fun kilograms(weightG: Int, locale: Locale): String = decimal(weightG / 1000.0, locale)

    /** All sets of an exercise in one short line: "3 × 12 · 30 kg", or "3 × 10–12 · 30–40 kg" if they differ. */
    fun sets(sets: List<SetValues>, locale: Locale): String {
        val strength = sets.filterIsInstance<SetValues.Strength>()
        if (strength.isEmpty()) return sets.firstOrNull()?.let { "${sets.size} × ${setValues(it, locale)}" }.orEmpty()
        val reps = listOf(strength.minOf { it.reps }, strength.maxOf { it.reps }).distinct().joinToString("–")
        return "${sets.size} × $reps · ${range(strength.map { it.weightG }, locale)} kg"
    }

    /** "30 → 32.5 kg", or "30–45 → 32.5–47.5 kg" if the sets have different weights. */
    fun weightChange(change: WeightChange, locale: Locale): String = "${range(change.fromG, locale)} → ${range(change.toG, locale)} kg"

    private fun range(weightsG: List<Int>, locale: Locale): String =
        listOf(weightsG.min(), weightsG.max()).distinct().joinToString("–") { kilograms(it, locale) }

    /** One optional decimal: 6.5 -> "6.5", 8.0 -> "8". */
    fun decimal(value: Double, locale: Locale): String =
        DecimalFormat("0.###", DecimalFormatSymbols.getInstance(locale)).format(value)

    /** 75 -> "1:15", 1200 -> "20:00". */
    fun minutesSeconds(totalSec: Int): String = "%d:%02d".format(totalSec / 60, totalSec % 60)

    /**
     * A set in one short line for small screens: "35 kg × 10", "1:00", "20:00 · 6.5 km/h · 8 %".
     * The units are the same in English and German, so no string resources are needed.
     */
    fun setValues(values: SetValues, locale: Locale): String = when (values) {
        is SetValues.Strength -> "${kilograms(values.weightG, locale)} kg × ${values.reps}"
        is SetValues.Timed -> minutesSeconds(values.durationSec)
        is SetValues.Cardio -> listOfNotNull(
            minutesSeconds(values.durationSec),
            values.speedKmh?.let { "${decimal(it, locale)} km/h" },
            values.inclinePercent?.let { "${decimal(it, locale)} %" },
        ).joinToString(" · ")
    }
}
