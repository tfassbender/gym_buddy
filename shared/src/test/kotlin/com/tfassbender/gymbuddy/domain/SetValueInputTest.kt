package com.tfassbender.gymbuddy.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test
import java.util.Locale

class SetValueInputTest {

    private val strength = SetValues.Strength(weightG = 42_500, reps = 12)
    private val cardio = SetValues.Cardio(durationSec = 600, speedKmh = 8.0)

    @Test
    fun `current values become editable text without unit`() {
        assertEquals("42,5", SetValueInput.text(strength, SetField.WEIGHT, Locale.GERMAN))
        assertEquals("42.5", SetValueInput.text(strength, SetField.WEIGHT, Locale.ENGLISH))
        assertEquals("12", SetValueInput.text(strength, SetField.REPS, Locale.GERMAN))
        assertEquals("10:00", SetValueInput.text(cardio, SetField.DURATION, Locale.GERMAN))
        assertEquals("8", SetValueInput.text(cardio, SetField.SPEED, Locale.GERMAN))
        assertEquals("", SetValueInput.text(cardio, SetField.INCLINE, Locale.GERMAN))
    }

    @Test
    fun `weight accepts comma and dot and any value, not only the step grid`() {
        assertEquals(SetValues.Strength(37_500, 12), SetValueInput.apply(strength, SetField.WEIGHT, "37,5"))
        assertEquals(SetValues.Strength(31_000, 12), SetValueInput.apply(strength, SetField.WEIGHT, " 31 "))
        assertEquals(SetValues.Strength(0, 12), SetValueInput.apply(strength, SetField.WEIGHT, "0"))
        assertNull(SetValueInput.apply(strength, SetField.WEIGHT, "-5"))
        assertNull(SetValueInput.apply(strength, SetField.WEIGHT, "abc"))
        assertNull(SetValueInput.apply(strength, SetField.WEIGHT, ""))
    }

    @Test
    fun `reps must be a whole number of at least one`() {
        assertEquals(SetValues.Strength(42_500, 8), SetValueInput.apply(strength, SetField.REPS, "8"))
        assertNull(SetValueInput.apply(strength, SetField.REPS, "0"))
        assertNull(SetValueInput.apply(strength, SetField.REPS, "8.5"))
    }

    @Test
    fun `durations accept m_ss, plain numbers are minutes for cardio and seconds for timed`() {
        assertEquals(cardio.copy(durationSec = 750), SetValueInput.apply(cardio, SetField.DURATION, "12:30"))
        assertEquals(cardio.copy(durationSec = 900), SetValueInput.apply(cardio, SetField.DURATION, "15"))
        assertEquals(SetValues.Timed(45), SetValueInput.apply(SetValues.Timed(60), SetField.DURATION, "45"))
        assertEquals(SetValues.Timed(45), SetValueInput.apply(SetValues.Timed(60), SetField.DURATION, ":45"))
        assertNull(SetValueInput.apply(cardio, SetField.DURATION, "1:75"))
        assertNull(SetValueInput.apply(cardio, SetField.DURATION, "1:5"))
        assertNull(SetValueInput.apply(cardio, SetField.DURATION, "0"))
    }

    @Test
    fun `optional cardio values are cleared by empty text or zero`() {
        assertEquals(cardio.copy(speedKmh = 9.5), SetValueInput.apply(cardio, SetField.SPEED, "9,5"))
        assertEquals(cardio.copy(speedKmh = null), SetValueInput.apply(cardio, SetField.SPEED, ""))
        assertEquals(cardio.copy(inclinePercent = null), SetValueInput.apply(cardio, SetField.INCLINE, "0"))
        assertEquals(cardio.copy(inclinePercent = 3.0), SetValueInput.apply(cardio, SetField.INCLINE, "3"))
        assertNull(SetValueInput.apply(cardio, SetField.SPEED, "fast"))
    }

    @Test
    fun `fields the variant does not have are rejected`() {
        assertNull(SetValueInput.apply(strength, SetField.SPEED, "5"))
        assertNull(SetValueInput.apply(SetValues.Timed(60), SetField.REPS, "5"))
    }
}
