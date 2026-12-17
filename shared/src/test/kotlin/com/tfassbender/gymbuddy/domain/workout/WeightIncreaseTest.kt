package com.tfassbender.gymbuddy.domain.workout

import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.Device
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.PlanUpdateDecided
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.SetCompleted
import com.tfassbender.gymbuddy.domain.JournalEntryPayload.WeightIncreaseDecided
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.SetValues.Strength
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

class WeightIncreaseTest {

    private val settings = AppSettings(defaultSets = 2, defaultReps = 12)

    private fun plan(vararg weightsG: Int) = Plan(
        id = "p", name = "A", position = 0,
        items = listOf(PlanItem("i", "x", 0, sets = weightsG.mapIndexed { i, w -> PlanItemSet("ps$i", i + 1, Strength(w, 12)) })),
    )

    private fun ids(prefix: String): IdGenerator {
        var next = 0
        return IdGenerator { "$prefix${++next}" }
    }

    /** A workout of [plan]; ids: w1 = the exercise, w2, w3, ... its sets. */
    private fun workout(plan: Plan, vararg payloads: JournalEntryPayload, settings: AppSettings = this.settings, nameKey: String = "leg_press"): WorkoutState {
        val exercise = Exercise(id = "x", nameKey = nameKey, type = ExerciseType.STRENGTH)
        val start = WorkoutStarter.fromPlan(plan, mapOf("x" to exercise), settings, ids("w"))
        val entries = (listOf(start) + payloads).mapIndexed { i, p -> WorkoutJournalEntry("e$i".padStart(4, '0'), "s", Device.PHONE, i * 1000L, p) }
        return requireNotNull(WorkoutEngine.fold(entries))
    }

    private fun WorkoutState.weightsAfter(plan: Plan): List<Int> =
        WeightIncrease.apply(PlanUpdates.apply(plan, this, ids("n")), this).items.single().sets.map { (it.target as Strength).weightG }

    private val plan = plan(30_000, 30_000)
    private val reached = arrayOf(SetCompleted("w2", Strength(30_000, 12)), SetCompleted("w3", Strength(30_000, 12)))

    @Test
    fun `asks once when the target is reached`() {
        assertNull(WeightIncrease.pendingQuestion(workout(plan, reached[0])))
        assertEquals("w1", WeightIncrease.pendingQuestion(workout(plan, *reached))?.sessionExerciseId)
        assertNull(WeightIncrease.pendingQuestion(workout(plan, *reached, WeightIncreaseDecided("w1", false))))
    }

    @Test
    fun `does not ask below the target, when switched off or without weight`() {
        assertNull(WeightIncrease.pendingQuestion(workout(plan, reached[0], SetCompleted("w3", Strength(30_000, 11)), PlanUpdateDecided("w1", false))))
        assertNull(WeightIncrease.pendingQuestion(workout(plan, *reached, settings = settings.copy(defaultSets = 3))))
        assertNull(WeightIncrease.pendingQuestion(workout(plan, *reached, settings = settings.copy(askWeightIncrease = false))))
        val bodyWeight = arrayOf(SetCompleted("w2", Strength(0, 12)), SetCompleted("w3", Strength(0, 12)))
        assertNull(WeightIncrease.pendingQuestion(workout(plan(0, 0), *bodyWeight)))
    }

    @Test
    fun `yes raises every set by one step and keeps the reps, the workout itself stays`() {
        val state = workout(plan, *reached, WeightIncreaseDecided("w1", true))
        val updated = WeightIncrease.apply(plan, state)

        assertEquals(listOf(Strength(32_500, 12), Strength(32_500, 12)), updated.items.single().sets.map { it.target })
        assertEquals(listOf(Strength(30_000, 12), Strength(30_000, 12)), state.exercise("w1")!!.sets.map { it.actual })
    }

    @Test
    fun `no or no answer leaves the plan as it is`() {
        assertEquals(plan, WeightIncrease.apply(plan, workout(plan, *reached)))
        assertEquals(plan, WeightIncrease.apply(plan, workout(plan, *reached, WeightIncreaseDecided("w1", false))))
    }

    @Test
    fun `save to plan is asked first and decides which weight is raised`() {
        val heavier = arrayOf(SetCompleted("w2", Strength(35_000, 12)), SetCompleted("w3", Strength(35_000, 12)))
        assertNull(WeightIncrease.pendingQuestion(workout(plan, *heavier)))

        val saved = workout(plan, *heavier, PlanUpdateDecided("w1", true), WeightIncreaseDecided("w1", true))
        assertEquals(WeightChange(listOf(35_000, 35_000), listOf(37_500, 37_500)), WeightIncrease.proposal(saved, saved.exercise("w1")!!))
        assertEquals(listOf(37_500, 37_500), saved.weightsAfter(plan))

        val declined = workout(plan, *heavier, PlanUpdateDecided("w1", false), WeightIncreaseDecided("w1", true))
        assertEquals(WeightChange(listOf(30_000, 30_000), listOf(32_500, 32_500)), WeightIncrease.proposal(declined, declined.exercise("w1")!!))
        assertEquals(listOf(32_500, 32_500), declined.weightsAfter(plan))
    }

    @Test
    fun `also works when workouts never change the plan on their own`() {
        val state = workout(plan, *reached, WeightIncreaseDecided("w1", true), settings = settings.copy(planUpdateMode = PlanUpdateMode.NEVER))

        assertEquals(listOf(32_500, 32_500), state.weightsAfter(plan))
    }

    @Test
    fun `an assisted machine gets less help`() {
        val state = workout(plan, *reached, WeightIncreaseDecided("w1", true), nameKey = "assisted_pull_up")

        assertEquals(listOf(27_500, 27_500), state.weightsAfter(plan))
    }
}
