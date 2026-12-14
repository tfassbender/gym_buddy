package com.tfassbender.gymbuddy.domain

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows

class ExerciseTest {

    @Test
    fun `an exercise needs a predefined or a custom name`() {
        assertThrows<IllegalArgumentException> { Exercise(id = "x", type = ExerciseType.STRENGTH) }
    }

    @Test
    fun `an exercise cannot have both a predefined and a custom name`() {
        assertThrows<IllegalArgumentException> {
            Exercise(id = "x", nameKey = "exercise_leg_press", customName = "Leg press", type = ExerciseType.STRENGTH)
        }
    }

    @Test
    fun `set values match only their exercise type`() {
        assertTrue(SetValues.Strength(10_000, 10).matches(ExerciseType.STRENGTH))
        assertTrue(SetValues.Timed(60).matches(ExerciseType.TIMED))
        assertTrue(SetValues.Cardio(600).matches(ExerciseType.CARDIO))
        assertFalse(SetValues.Timed(60).matches(ExerciseType.STRENGTH))
    }
}
