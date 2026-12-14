package com.tfassbender.gymbuddy.domain

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class SetValueStepsTest {

    @Test
    fun `weight moves by the exercise's step and stops at zero`() {
        val values = SetValues.Strength(weightG = 2_000, reps = 10)

        assertEquals(SetValues.Strength(4_500, 10), values.adjust(SetField.WEIGHT, +1, weightStepG = 2_500))
        assertEquals(SetValues.Strength(0, 10), values.adjust(SetField.WEIGHT, -1, weightStepG = 2_500))
    }

    @Test
    fun `reps stop at one`() {
        assertEquals(SetValues.Strength(0, 1), SetValues.Strength(0, 1).adjust(SetField.REPS, -1, 2_500))
    }

    @Test
    fun `durations stop at one step`() {
        assertEquals(SetValues.Timed(5), SetValues.Timed(5).adjust(SetField.DURATION, -1, 0))
        assertEquals(SetValues.Cardio(1_260), SetValues.Cardio(1_200).adjust(SetField.DURATION, +1, 0))
    }

    @Test
    fun `optional cardio values start from zero and become null again at zero`() {
        val withSpeed = SetValues.Cardio(600).adjust(SetField.SPEED, +1, 0)
        assertEquals(0.5, (withSpeed as SetValues.Cardio).speedKmh)

        assertEquals(SetValues.Cardio(600), withSpeed.adjust(SetField.SPEED, -1, 0))
    }

    @Test
    fun `repeated decimal steps stay on the step grid`() {
        var values: SetValues = SetValues.Cardio(600)
        repeat(13) { values = values.adjust(SetField.INCLINE, +1, 0) }

        assertEquals(6.5, (values as SetValues.Cardio).inclinePercent)
    }

    @Test
    fun `fields of another variant are ignored`() {
        assertEquals(SetValues.Timed(60), SetValues.Timed(60).adjust(SetField.WEIGHT, +1, 2_500))
    }
}
