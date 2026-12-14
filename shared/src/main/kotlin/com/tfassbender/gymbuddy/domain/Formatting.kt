package com.tfassbender.gymbuddy.domain

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

/** Number formatting shared by phone and watch. The unit ("kg", "s") is added by the UI's string resources. */
object Formatting {

    /** 32500 g -> "32.5" (English) or "32,5" (German); whole kilograms without decimals: "30". */
    fun kilograms(weightG: Int, locale: Locale): String = decimal(weightG / 1000.0, locale)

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
