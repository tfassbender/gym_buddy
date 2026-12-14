package com.tfassbender.gymbuddy.ui.common

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.Formatting
import com.tfassbender.gymbuddy.domain.SetField
import com.tfassbender.gymbuddy.domain.SetValues
import com.tfassbender.gymbuddy.domain.displayName
import java.util.Locale

// Small text helpers that turn domain values into UI text in the current language.

@Composable
@ReadOnlyComposable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** "de" or "en": the language of the catalog names (the app supports only these two). */
@Composable
@ReadOnlyComposable
fun currentLanguage(): String = if (currentLocale().language == "de") "de" else "en"

@Composable
@ReadOnlyComposable
fun Exercise.localizedName(): String = displayName(currentLanguage())

@Composable
@ReadOnlyComposable
fun ExerciseType.label(): String = stringResource(
    when (this) {
        ExerciseType.STRENGTH -> R.string.type_strength
        ExerciseType.CARDIO -> R.string.type_cardio
        ExerciseType.TIMED -> R.string.type_timed
    },
)

@Composable
@ReadOnlyComposable
fun SetField.label(): String = stringResource(
    when (this) {
        SetField.WEIGHT -> R.string.field_weight
        SetField.REPS -> R.string.field_reps
        SetField.DURATION -> R.string.field_duration
        SetField.SPEED -> R.string.field_speed
        SetField.INCLINE -> R.string.field_incline
    },
)

@Composable
@ReadOnlyComposable
fun formatKg(weightG: Int): String = stringResource(R.string.unit_kg, Formatting.kilograms(weightG, currentLocale()))

/** "Seat 4 · Handles 2"; settings without a value are left out. */
fun List<ExerciseSetting>.summary(): String =
    filter { it.value.isNotBlank() }.joinToString(" · ") { "${it.key} ${it.value}" }

/** The text of one set field, e.g. "32.5 kg", "12", "1:00", "6.5 km/h" or "–" for an unset optional value. */
@Composable
@ReadOnlyComposable
fun SetValues.formatField(field: SetField): String {
    val locale = currentLocale()
    return when (this) {
        is SetValues.Strength -> if (field == SetField.WEIGHT) formatKg(weightG) else reps.toString()
        is SetValues.Timed -> Formatting.minutesSeconds(durationSec)
        is SetValues.Cardio -> when (field) {
            SetField.SPEED -> speedKmh?.let { stringResource(R.string.unit_kmh, Formatting.decimal(it, locale)) } ?: "–"
            SetField.INCLINE -> inclinePercent?.let { stringResource(R.string.unit_percent, Formatting.decimal(it, locale)) } ?: "–"
            else -> Formatting.minutesSeconds(durationSec)
        }
    }
}
