package com.tfassbender.gymbuddy.data.db

import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.HeartRateSample
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SessionExercise
import com.tfassbender.gymbuddy.domain.SetLog

// Mapping between Room entities and the :shared domain classes. Repositories use these; the UI only sees domain classes.

fun ExerciseEntity.toDomain() = Exercise(
    id = id, nameKey = nameKey, customName = customName, type = type, weightStepG = weightStepG,
    defaultSettings = defaultSettings, info = info, location = location, photoUri = photoUri, archived = archived,
)

fun Exercise.toEntity() = ExerciseEntity(
    id = id, nameKey = nameKey, customName = customName, type = type, weightStepG = weightStepG,
    defaultSettings = defaultSettings, info = info, location = location, photoUri = photoUri, archived = archived,
)

fun PlanWithItems.toDomain() = Plan(
    id = plan.id, name = plan.name, position = plan.position,
    restBetweenSetsSec = plan.restBetweenSetsSec, restBetweenExercisesSec = plan.restBetweenExercisesSec,
    archived = plan.archived,
    items = items.map { it.toDomain() }.sortedBy { it.position },
)

private fun PlanItemWithSets.toDomain() = PlanItem(
    id = item.id, exerciseId = item.exerciseId, position = item.position, settings = item.settings,
    restBetweenSetsSec = item.restBetweenSetsSec, restAfterExerciseSec = item.restAfterExerciseSec, note = item.note,
    sets = sets.map { PlanItemSet(id = it.id, setNumber = it.setNumber, target = it.target.toDomain()) }
        .sortedBy { it.setNumber },
)

/** Splits the plan aggregate into its rows, for [PlanDao.replace]. */
data class PlanRows(val plan: PlanEntity, val items: List<PlanItemEntity>, val sets: List<PlanItemSetEntity>)

fun Plan.toRows() = PlanRows(
    plan = PlanEntity(id, name, position, restBetweenSetsSec, restBetweenExercisesSec, archived),
    items = items.map {
        PlanItemEntity(it.id, id, it.exerciseId, it.position, it.settings, it.restBetweenSetsSec, it.restAfterExerciseSec, it.note)
    },
    sets = items.flatMap { item ->
        item.sets.map { PlanItemSetEntity(it.id, item.id, it.setNumber, SetValuesColumns.of(it.target)) }
    },
)

/** [heartRate] is loaded separately and left out for lists. */
fun SessionWithExercises.toDomain(heartRate: List<HeartRateSampleEntity> = emptyList()) = Session(
    id = session.id, planId = session.planId, planName = session.planName, startedOn = session.startedOn,
    startedAt = session.startedAt, endedAt = session.endedAt, pausedDurationSec = session.pausedDurationSec,
    avgHeartRate = session.avgHeartRate, restingKcal = session.restingKcal, bodyWeightG = session.bodyWeightG,
    heartRateSamples = heartRate.map { HeartRateSample(it.time, it.bpm) },
    exercises = exercises.map { it.toDomain() }.sortedBy { it.position },
)

private fun SessionExerciseWithSets.toDomain() = SessionExercise(
    id = exercise.id, exerciseId = exercise.exerciseId, planItemId = exercise.planItemId,
    position = exercise.position, skipped = exercise.skipped, settings = exercise.settings, note = exercise.note,
    sets = sets.map {
        SetLog(
            id = it.id, planItemSetId = it.planItemSetId, setNumber = it.setNumber, target = it.target.toDomain(),
            actual = it.actual?.toDomain(), completedAt = it.completedAt, heartRate = it.heartRate, activeKcal = it.activeKcal,
        )
    }.sortedBy { it.setNumber },
)

/** Splits the session aggregate into its rows, for [SessionDao.insert]. */
data class SessionRows(
    val session: SessionEntity,
    val exercises: List<SessionExerciseEntity>,
    val sets: List<SetLogEntity>,
    val heartRate: List<HeartRateSampleEntity>,
)

fun Session.toRows() = SessionRows(
    session = SessionEntity(id, planId, planName, startedOn, startedAt, endedAt, pausedDurationSec, avgHeartRate, restingKcal, bodyWeightG),
    exercises = exercises.map {
        SessionExerciseEntity(it.id, id, it.exerciseId, it.planItemId, it.position, it.skipped, it.settings, it.note)
    },
    sets = exercises.flatMap { exercise ->
        exercise.sets.map {
            SetLogEntity(
                id = it.id, sessionExerciseId = exercise.id, planItemSetId = it.planItemSetId, setNumber = it.setNumber,
                target = SetValuesColumns.of(it.target), actual = it.actual?.let(SetValuesColumns::of),
                completedAt = it.completedAt, heartRate = it.heartRate, activeKcal = it.activeKcal,
            )
        }
    },
    heartRate = heartRateSamples.map { HeartRateSampleEntity(id, it.time, it.bpm) },
)
