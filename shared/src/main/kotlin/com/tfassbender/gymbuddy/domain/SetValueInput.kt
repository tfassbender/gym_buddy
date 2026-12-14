package com.tfassbender.gymbuddy.domain

import java.util.Locale

/**
 * Typed input for one set field (the number dialog of the phone), as an alternative to the +/- steps.
 * Units of the text: weight in kg, reps as a whole number, speed in km/h, incline in percent.
 * Durations accept "m:ss"; a plain number means minutes for cardio and seconds for timed exercises.
 */
object SetValueInput {

    /** The current value as editable text, without unit: "42.5" / "42,5", "12", "10:00", "" for an unset optional value. */
    fun text(values: SetValues, field: SetField, locale: Locale): String = when (values) {
        is SetValues.Strength -> if (field == SetField.WEIGHT) Formatting.kilograms(values.weightG, locale) else values.reps.toString()
        is SetValues.Timed -> Formatting.minutesSeconds(values.durationSec)
        is SetValues.Cardio -> when (field) {
            SetField.SPEED -> values.speedKmh?.let { Formatting.decimal(it, locale) }.orEmpty()
            SetField.INCLINE -> values.inclinePercent?.let { Formatting.decimal(it, locale) }.orEmpty()
            else -> Formatting.minutesSeconds(values.durationSec)
        }
    }

    /**
     * Applies the typed [text] to [field], or returns null if the text is not a valid value.
     * The minimums are the same as for the +/- steps: weight 0, reps 1, duration 1 s.
     * An empty (or zero) optional cardio value clears it.
     */
    fun apply(values: SetValues, field: SetField, text: String): SetValues? {
        val input = text.trim()
        return when (values) {
            is SetValues.Strength -> when (field) {
                SetField.WEIGHT -> parseDecimal(input)?.takeIf { it >= 0 && it <= MAX_WEIGHT_KG }
                    ?.let { values.copy(weightG = Math.round(it * 1000).toInt()) }
                SetField.REPS -> input.toIntOrNull()?.takeIf { it in 1..MAX_REPS }?.let { values.copy(reps = it) }
                else -> null
            }
            is SetValues.Timed -> if (field == SetField.DURATION) {
                parseDuration(input, plainNumberUnitSec = 1)?.let { values.copy(durationSec = it) }
            } else {
                null
            }
            is SetValues.Cardio -> when (field) {
                SetField.DURATION -> parseDuration(input, plainNumberUnitSec = 60)?.let { values.copy(durationSec = it) }
                SetField.SPEED -> parseOptional(input, MAX_SPEED_KMH)?.let { values.copy(speedKmh = it.value) }
                SetField.INCLINE -> parseOptional(input, MAX_INCLINE_PERCENT)?.let { values.copy(inclinePercent = it.value) }
                else -> null
            }
        }
    }

    /** "42,5" and "42.5" are both accepted, whatever the device language. */
    private fun parseDecimal(text: String): Double? = text.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }

    /** "m:ss" (seconds 0–59) or a plain whole number in [plainNumberUnitSec]. At least 1 s. */
    private fun parseDuration(text: String, plainNumberUnitSec: Int): Int? {
        val seconds = if (':' in text) {
            val parts = text.split(':')
            if (parts.size != 2) return null
            val minutes = parts[0].ifEmpty { "0" }.toIntOrNull() ?: return null
            val secs = parts[1].toIntOrNull()?.takeIf { parts[1].length == 2 && it in 0..59 } ?: return null
            if (minutes < 0) return null
            minutes * 60 + secs
        } else {
            val number = text.toIntOrNull() ?: return null
            number * plainNumberUnitSec
        }
        return seconds.takeIf { it in 1..MAX_DURATION_SEC }
    }

    /** Wraps the result so "clear the value" (null) differs from "invalid input". */
    private class Optional(val value: Double?)

    private fun parseOptional(text: String, max: Double): Optional? {
        if (text.isEmpty()) return Optional(null)
        val number = parseDecimal(text)?.takeIf { it >= 0 && it <= max } ?: return null
        return Optional(number.takeIf { it > 0.0 })
    }

    private const val MAX_WEIGHT_KG = 1000.0
    private const val MAX_REPS = 1000
    private const val MAX_DURATION_SEC = 24 * 60 * 60
    private const val MAX_SPEED_KMH = 100.0
    private const val MAX_INCLINE_PERCENT = 100.0
}
