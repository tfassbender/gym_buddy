package com.tfassbender.gymbuddy.domain

import kotlinx.serialization.Serializable

@Serializable
enum class Sex { FEMALE, MALE }

/** What the user told about their body, for the calorie estimate. Everything is optional; null = not set. */
@Serializable
data class BodyData(
    val weightG: Int? = null,
    val heightCm: Int? = null,
    val birthYear: Int? = null,
    val sex: Sex? = null,
)

/** The body values that are typed as a number. */
enum class BodyField { WEIGHT, HEIGHT, BIRTH_YEAR }

/** Typed input for one [BodyField]: weight in kg, height in cm, birth year with four digits. */
object BodyDataInput {

    /** Applies the typed [text], or returns null if it is not a plausible value. An empty text clears the value. */
    fun apply(body: BodyData, field: BodyField, text: String, currentYear: Int): BodyData? {
        val input = text.trim()
        val clear = input.isEmpty()
        return when (field) {
            BodyField.WEIGHT -> {
                val kg = input.replace(',', '.').toDoubleOrNull()?.takeIf { it in 20.0..400.0 }
                if (kg == null && !clear) null else body.copy(weightG = kg?.let { Math.round(it * 1000).toInt() })
            }
            BodyField.HEIGHT -> {
                val cm = input.toIntOrNull()?.takeIf { it in 100..250 }
                if (cm == null && !clear) null else body.copy(heightCm = cm)
            }
            BodyField.BIRTH_YEAR -> {
                val year = input.toIntOrNull()?.takeIf { it in currentYear - 110..currentYear - 5 }
                if (year == null && !clear) null else body.copy(birthYear = year)
            }
        }
    }
}
