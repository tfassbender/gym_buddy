package com.tfassbender.gymbuddy.data.db

import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.GymBuddyJson
import com.tfassbender.gymbuddy.domain.JournalEntryPayload
import com.tfassbender.gymbuddy.domain.Plan
import com.tfassbender.gymbuddy.domain.PlanItem
import com.tfassbender.gymbuddy.domain.PlanItemSet
import com.tfassbender.gymbuddy.domain.Session
import com.tfassbender.gymbuddy.domain.SessionExercise
import com.tfassbender.gymbuddy.domain.SetLog
import com.tfassbender.gymbuddy.domain.WorkoutJournalEntry
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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

fun SessionWithExercises.toDomain() = Session(
    id = session.id, planId = session.planId, planName = session.planName, startedOn = session.startedOn,
    startedAt = session.startedAt, endedAt = session.endedAt, pausedDurationSec = session.pausedDurationSec,
    avgHeartRate = session.avgHeartRate,
    exercises = exercises.map { it.toDomain() }.sortedBy { it.position },
)

private fun SessionExerciseWithSets.toDomain() = SessionExercise(
    id = exercise.id, exerciseId = exercise.exerciseId, planItemId = exercise.planItemId,
    position = exercise.position, skipped = exercise.skipped, settings = exercise.settings, note = exercise.note,
    sets = sets.map {
        SetLog(
            id = it.id, planItemSetId = it.planItemSetId, setNumber = it.setNumber, target = it.target.toDomain(),
            actual = it.actual?.toDomain(), completedAt = it.completedAt, heartRate = it.heartRate,
        )
    }.sortedBy { it.setNumber },
)

/** Splits the session aggregate into its rows, for [SessionDao.insert]. */
data class SessionRows(
    val session: SessionEntity,
    val exercises: List<SessionExerciseEntity>,
    val sets: List<SetLogEntity>,
)

fun Session.toRows() = SessionRows(
    session = SessionEntity(id, planId, planName, startedOn, startedAt, endedAt, pausedDurationSec, avgHeartRate),
    exercises = exercises.map {
        SessionExerciseEntity(it.id, id, it.exerciseId, it.planItemId, it.position, it.skipped, it.settings, it.note)
    },
    sets = exercises.flatMap { exercise ->
        exercise.sets.map {
            SetLogEntity(
                id = it.id, sessionExerciseId = exercise.id, planItemSetId = it.planItemSetId, setNumber = it.setNumber,
                target = SetValuesColumns.of(it.target), actual = it.actual?.let(SetValuesColumns::of),
                completedAt = it.completedAt, heartRate = it.heartRate,
            )
        }
    },
)

fun WorkoutJournalEntry.toEntity(): JournalEntryEntity {
    val payloadJson = GymBuddyJson.encodeToString(JournalEntryPayload.serializer(), payload)
    // The "type" discriminator written by kotlinx.serialization is the entry type (e.g. "SetCompleted").
    val type = GymBuddyJson.parseToJsonElement(payloadJson).jsonObject.getValue("type").jsonPrimitive.content
    return JournalEntryEntity(id, sessionId, device, timestamp, type, payloadJson)
}

fun JournalEntryEntity.toDomain() = WorkoutJournalEntry(
    id = id, sessionId = sessionId, device = device, timestamp = timestamp,
    payload = GymBuddyJson.decodeFromString(JournalEntryPayload.serializer(), payload),
)
