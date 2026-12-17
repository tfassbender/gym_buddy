package com.tfassbender.gymbuddy.domain

import com.tfassbender.gymbuddy.domain.catalog.ExerciseCatalog
import java.util.Locale
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class ExerciseFactoryTest {

    private val ids = IdGenerator { "id" }

    @Test
    fun `a catalog exercise gets its type and setting keys in the current language`() {
        val entry = requireNotNull(ExerciseCatalog.find("leg_press"))

        val exercise = ExerciseFactory.fromCatalog(entry, "de", AppSettings(weightStepG = 5_000), ids)

        assertEquals("leg_press", exercise.nameKey)
        assertEquals(ExerciseType.STRENGTH, exercise.type)
        assertEquals(5_000, exercise.weightStepG)
        assertEquals(listOf("Sitzposition", "Fußposition"), exercise.defaultSettings.map { it.key })
    }

    @Test
    fun `catalog names are translated, custom names are shown as entered`() {
        val catalogExercise = Exercise(id = "a", nameKey = "leg_press", type = ExerciseType.STRENGTH)
        val customExercise = ExerciseFactory.custom("  My machine ", ExerciseType.STRENGTH, AppSettings(), ids)

        assertEquals("Beinpresse", catalogExercise.displayName("de"))
        assertEquals("Leg press", catalogExercise.displayName("en"))
        assertEquals("My machine", customExercise.displayName("de"))
    }

    @Test
    fun `catalog keys are unique`() {
        val keys = ExerciseCatalog.all.map { it.key }

        assertEquals(keys.size, keys.toSet().size)
        assertTrue(keys.all { it.matches(Regex("[a-z_]+")) })
    }

    @Test
    fun `weights are formatted per locale without needless decimals`() {
        assertEquals("32.5", Formatting.kilograms(32_500, Locale.ENGLISH))
        assertEquals("32,5", Formatting.kilograms(32_500, Locale.GERMAN))
        assertEquals("30", Formatting.kilograms(30_000, Locale.GERMAN))
        assertEquals("20:00", Formatting.minutesSeconds(1_200))
    }

    @Test
    fun `a set fits in one short line`() {
        assertEquals("32,5 kg × 10", Formatting.setValues(SetValues.Strength(32_500, 10), Locale.GERMAN))
        assertEquals("1:00", Formatting.setValues(SetValues.Timed(60), Locale.ENGLISH))
        assertEquals("20:00 · 6.5 km/h", Formatting.setValues(SetValues.Cardio(1_200, speedKmh = 6.5), Locale.ENGLISH))
    }

    @Test
    fun `only default exercises that are missing are created`() {
        val existing = Exercise(id = "mine", nameKey = "leg_press", type = ExerciseType.STRENGTH, archived = true)

        val missing = ExerciseFactory.missingDefaults(listOf(existing), "en", AppSettings(), ids)

        assertEquals(ExerciseCatalog.defaults.size - 1, missing.size)
        assertEquals(0, missing.count { it.nameKey == "leg_press" })
    }
}
