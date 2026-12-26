# Gym Buddy – Data Model Concept

Status: **confirmed** (2026-12-14). This document refines the first draft in [plan.md §5 "Data model"](plan.md#data-model) and is the basis for the implementation. All decisions taken during the review are listed in [§9](#9-decisions).

---

## 1. Overview

The domain has three areas:

| Area | What it holds | Lifetime |
|---|---|---|
| **Setup** | `Exercise`, `Plan`, `PlanItem`, `PlanItemSet` | Edited on the phone; read-only copy on the watch |
| **Running workout** | `WorkoutJournalEntry` | Only while a workout runs (and until the phone has stored the result) |
| **History** | `Session`, `SessionExercise`, `SetLog` | Written once by the phone when a workout ends; never changed afterwards |

The key idea: **a running workout is only a journal**: an append-only list of persisted entries, one per user action (set done, weight changed, …). The workout state (current exercise, set, rest timer, …) is computed from the journal. When the workout ends, the phone turns the merged journal into the history entities. History is therefore a *projection* of the journal, not something that is updated live.

```mermaid
flowchart LR
    Plan["Plan + PlanItems + Sets"] -- "start: snapshot" --> Started["WorkoutStarted entry"]
    Started --> Journal["Workout journal (phone + watch)"]
    Journal -- "fold" --> State["WorkoutState (in memory, UI)"]
    Journal -- "end: build once (phone)" --> History["Session + SessionExercise + SetLog"]
    Journal -- "plan updates the user accepted (phone, at the end)" --> Plan
```

## 2. General rules

- **IDs are UUIDs** (stored as `String` in Room). Both devices create data offline, and a server sync may follow.
- **Weights in grams** (`Int`, e.g. 32.5 kg = `32500`), so comparisons and +/- steps are exact. The UI shows kg. Durations in **seconds** (`Int`), distances in **meters** (`Int`), speed in **km/h**, incline in **percent**.
- **Timestamps** are epoch milliseconds (`Long`, UTC). Shown in local time in the UI.
- **Archive instead of delete** for `Exercise` and `Plan`, so history keeps its references.
- **Copy, don't reference, where history or plans must stay stable:**
  - A plan item copies the exercise's default settings when it is added.
  - A workout copies the whole plan into its `WorkoutStarted` journal entry.
  - A session stores target and actual values per set.
- **Domain classes live in `:shared`** (plain Kotlin, no Android). Room entities in `:app` / `:wear` map to them. Value objects (settings list, set values) are stored as JSON columns or flat columns, see below.
- **Naming:** "Exercise" is used in code *and* UI (leg press, treadmill, dumbbell curl, plank). There is no separate machine entity.

## 3. Entity diagram (persistent, phone)

### Overview

Only the most important fields; all fields are in the detailed diagram below. `weight + reps` stands for the set values of a strength exercise; timed and cardio exercises use duration and cardio values instead (see `SetValues` in §4).

**Settings vs. set values:**
- **Settings** (seat position, back rest, …) belong to the *exercise* and are the same for all its sets: `PlanItem.settings`, `SessionExercise.settings`.
- **Set values** (weight, reps, duration, …) belong to *each set*: `PlanItemSet.target` in the plan, `SetLog.target` and `SetLog.actual` in the history. The weight can therefore differ per set (warm-up, drop sets), both as a target and in what was actually done.
- During a workout, a weight change on the phone or watch is stored as a `SetValuesChanged` journal entry and ends up in `SetLog.actual` (see §6 for which sets it affects).

How to read it:
- **Filled diamond** (`◆──`): the whole owns its parts. Deleting the plan deletes its items; a session owns its exercises and sets.
- **Plain arrow** (`──>`): a reference by id to something that exists on its own (a plan item *uses* an exercise).
- **Dashed arrow** (`..>`): an optional reference; the target may no longer exist, or the item was added during the workout. Exception: the journal entries are no reference, they are *converted* into a session when the workout ends.
- Numbers are cardinalities: `1` = exactly one, `0..1` = optional, `*` = many.

```mermaid
classDiagram
    direction TB

    namespace Setup {
        class Exercise {
            name
            type: Strength / Cardio / Timed
            weightStepG
            defaultSettings
        }
        class Plan {
            name
            restBetweenSets
            restBetweenExercises
        }
        class PlanItem {
            position
            settings: seat, back rest, ...
        }
        class PlanItemSet {
            setNumber
            target: weight + reps
        }
    }

    namespace RunningWorkout {
        class WorkoutJournalEntry {
            type
            timestamp
            device
        }
    }

    namespace History {
        class Session {
            planName
            startedAt / endedAt
        }
        class SessionExercise {
            position
            skipped
            settings: seat, back rest, ...
        }
        class SetLog {
            setNumber
            target: weight + reps
            actual: weight + reps
        }
    }

    Plan "1" *-- "*" PlanItem : contains
    PlanItem "1" *-- "*" PlanItemSet : targets per set
    PlanItem "*" --> "1" Exercise : uses

    WorkoutJournalEntry "*" ..> "1" Session : turned into at the end

    Session "1" *-- "*" SessionExercise : contains
    SessionExercise "1" *-- "*" SetLog : sets done
    SessionExercise "*" --> "1" Exercise : performed
    SessionExercise "*" ..> "0..1" PlanItem : planned as
    SetLog "*" ..> "0..1" PlanItemSet : planned as
    Session "*" ..> "0..1" Plan : started from

    note for Exercise "An exercise\n(leg press, treadmill, dumbbell curl, plank)"
    note for Plan "A training plan (plan A / B)"
    note for PlanItem "One exercise in a plan"
    note for PlanItemSet "Target of one set:\nweight + reps, duration or cardio values"
    note for WorkoutJournalEntry "One persisted action of a running workout\n(set done, weight changed, ...)"
    note for Session "One finished workout"
    note for SessionExercise "One exercise as actually done"
    note for SetLog "One set: planned vs. actually done"
```

### Details

```mermaid
erDiagram
    EXERCISE ||--o{ PLAN_ITEM : "used in"
    PLAN ||--o{ PLAN_ITEM : contains
    PLAN_ITEM ||--|{ PLAN_ITEM_SET : "has targets"
    PLAN |o--o{ SESSION : "started from"
    SESSION ||--|{ SESSION_EXERCISE : contains
    EXERCISE ||--o{ SESSION_EXERCISE : performed
    PLAN_ITEM |o--o{ SESSION_EXERCISE : "planned as"
    SESSION_EXERCISE ||--|{ SET_LOG : records
    PLAN_ITEM_SET |o--o{ SET_LOG : "planned as"
    SESSION ||--o{ WORKOUT_JOURNAL_ENTRY : "built from"

    EXERCISE {
        uuid id PK
        string nameKey "predefined, translated"
        string customName "free text"
        enum type "STRENGTH, CARDIO, TIMED"
        int weightStepG
        json defaultSettings
        string info
        string location
        string photoUri
        bool archived
    }
    PLAN {
        uuid id PK
        string name
        int position
        int restBetweenSetsSec
        int restBetweenExercisesSec "0 = off"
        bool archived
    }
    PLAN_ITEM {
        uuid id PK
        uuid planId FK
        uuid exerciseId FK
        int position
        json settings
        int restBetweenSetsSec "nullable override"
        int restAfterExerciseSec "nullable override"
        string note
    }
    PLAN_ITEM_SET {
        uuid id PK
        uuid planItemId FK
        int setNumber
        setvalues target
    }
    SESSION {
        uuid id PK
        uuid planId FK "nullable = free workout"
        string planName "snapshot, nullable"
        enum startedOn "PHONE, WATCH"
        long startedAt
        long endedAt
        int pausedDurationSec
        int avgHeartRate
    }
    SESSION_EXERCISE {
        uuid id PK
        uuid sessionId FK
        uuid exerciseId FK
        uuid planItemId FK "nullable = added in workout"
        int position "actual order"
        bool skipped
        json settings "snapshot"
        string note "snapshot"
    }
    SET_LOG {
        uuid id PK
        uuid sessionExerciseId FK
        uuid planItemSetId FK "nullable = added in workout"
        int setNumber
        setvalues target
        setvalues actual "nullable = not done"
        long completedAt
        int heartRate
    }
    WORKOUT_JOURNAL_ENTRY {
        uuid id PK
        uuid sessionId
        enum device "PHONE, WATCH"
        long timestamp
        string type
        json payload
    }
```

## 4. Value objects

### `ExerciseSetting`
An ordered list of free key/value pairs, e.g. `Seat position = 6`, `Foot plate = high`.

| Field | Type | Notes |
|---|---|---|
| `key` | String | Free text |
| `value` | String | Free text (not a number: "high", "3 / left" are valid) |

Stored as a JSON array in `Exercise.defaultSettings`, `PlanItem.settings` and `SessionExercise.settings`. Settings are per exercise, not per set.

### `SetValues` (target and actual values of one set)
Which fields are used depends on the exercise type. In the domain this is a sealed type; in Room it is stored as flat nullable columns (prefix `target_` / `actual_` via `@Embedded`), so history can be queried for progress charts.

| Type | Domain class | Fields |
|---|---|---|
| Strength | `StrengthValues` | `weightG: Int`, `reps: Int` |
| Timed | `TimedValues` | `durationSec: Int` |
| Cardio | `CardioValues` | `durationSec: Int`, `speedKmh: Double?`, `inclinePercent: Double?`, `distanceM: Int?` |

```kotlin
sealed interface SetValues {
    data class Strength(val weightG: Int, val reps: Int) : SetValues
    data class Timed(val durationSec: Int) : SetValues
    data class Cardio(
        val durationSec: Int,
        val speedKmh: Double? = null,
        val inclinePercent: Double? = null,
        val distanceM: Int? = null,
    ) : SetValues
}
```

The exercise's `type` decides which variant is valid; the repository rejects mismatches. Free text for cardio ("Program: Hill, level 8") goes into `PlanItem.note`, not into the set values.

## 5. Setup entities

### `Exercise`
Something the user trains: a machine, a free-weight or a body-weight exercise ("Leg press", "Treadmill", "Dumbbell curl", "Plank"). A cable tower used for curls and pushdowns is two exercises.

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | |
| `nameKey` | String? | Key of a predefined exercise in `ExerciseCatalog` (translated in the UI), e.g. `leg_press` |
| `customName` | String? | Free-text name. Exactly one of `nameKey` / `customName` is set |
| `type` | `ExerciseType` | `STRENGTH`, `CARDIO`, `TIMED`. Fixed after the exercise is used in a session |
| `weightStepG` | Int | Step for +/- buttons in grams. Default from settings (2500 = 2.5 kg). Only used for strength |
| `defaultSettings` | List&lt;ExerciseSetting&gt; | Copied into new plan items |
| `info` | String? | 🔵 Shown when selected |
| `location` | String? | 🔵 Machine number / location in the gym |
| `photoUri` | String? | ⚪ Own photo |
| `archived` | Boolean | Hidden from pickers, kept for history |

**Predefined exercises** are a catalog in code (`PredefinedExercise`: name key, type, typical settings keys), not database rows. Picking one from the list creates a normal `Exercise` row with its `nameKey`. This keeps the database free of unused entries and lets the catalog change with app updates.

### `Plan`
| Field | Type | Notes |
|---|---|---|
| `id` | UUID | |
| `name` | String | "Plan A · Chest & arms" |
| `position` | Int | Order in the plan list |
| `restBetweenSetsSec` | Int | Default from settings (90). Shown in the plan header (mockup phone-02) |
| `restBetweenExercisesSec` | Int | Default from settings (120); `0` = switched off |
| `archived` | Boolean | |

### `PlanItem`
One exercise in a plan.

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | |
| `planId` | UUID | |
| `exerciseId` | UUID | The same exercise may appear more than once in a plan |
| `position` | Int | Order in the plan |
| `settings` | List&lt;ExerciseSetting&gt; | Own copy, edited independently of the exercise |
| `restBetweenSetsSec` | Int? | Override; `null` = use the plan's value |
| `restAfterExerciseSec` | Int? | Override; `null` = use the plan's value |
| `note` | String? | Free text, e.g. the cardio program. Shown during the workout |

### `PlanItemSet`
The target of one set. The number of sets of an exercise is the number of rows.

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | |
| `planItemId` | UUID | |
| `setNumber` | Int | 1-based, gapless; renumbered when a set is removed |
| `target` | SetValues | Matches the exercise's type |

New sets copy the values of the previous set; the first set of a new item uses the default from settings (12 reps, weight 0 / last used).

## 6. Running workout: `WorkoutJournalEntry`

Every user action is stored as one immutable journal entry. The entries of a session form the **workout journal**. Both devices store the journal of the running workout; the state is computed with `fold(entries) → WorkoutState` in `:shared`.

**Example.** Plan A starts with butterfly, 3 × 10 at 35 kg. The journal after the first few minutes:

| # | Time | Device | Entry | Resulting state |
|---|---|---|---|---|
| 1 | 18:00:00 | watch | `WorkoutStarted` (plan A, snapshot with set ids s1, s2, s3) | Butterfly, set 1/3, 35 kg × 10 |
| 2 | 18:00:40 | watch | `SetValuesChanged` s1 → 37.5 kg × 10 | Set 1/3, 37.5 kg (s2, s3 also 37.5 by the +/- rule) |
| 3 | 18:01:30 | watch | `SetCompleted` s1, 37.5 kg × 10 | Rest 90 s, then set 2/3 |
| 4 | 18:02:10 | phone | `RestSkipped` | Set 2/3 |
| 5 | 18:03:00 | watch | `SetCompleted` s2, 37.5 kg × 8 | Rest 90 s, then set 3/3 |

Nobody stores "current exercise: butterfly, set 3" anywhere: that state is recomputed from the 5 entries, the same way on both devices. When the workout ends, the phone turns the journal into one `Session` with its `SessionExercise`s and `SetLog`s (s1: target 35 × 10, actual 37.5 × 10; …).

Naming: the persisted record is a *journal entry*. When an entry is sent live to the other device, the transport message is just a wrapper around it (`JournalEntryMessage`); there is no separate "event" class.

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | Duplicates are ignored by id |
| `sessionId` | UUID | Created by the device that starts the workout |
| `device` | `Device` | `PHONE`, `WATCH` |
| `timestamp` | Long | Order of entries; tie-breaker: `id`. `WorkoutStarted` is always applied first, even if another entry has the same or an earlier timestamp (clocks of phone and watch can differ) |
| `type` | String | Entry type, see below |
| `payload` | JSON | Type-specific data (kotlinx.serialization, sealed class `JournalEntryPayload`) |

### Stable ids inside a workout
Entries never refer to exercises or sets by position or set number, because both can change during the workout (reorder, add, remove) and both devices may do so offline. Instead:
- **`sessionExerciseId`**: created per exercise in `WorkoutStarted` or `ExerciseAdded`. Becomes `SessionExercise.id`.
- **`setId`**: created per set in `WorkoutStarted`, `ExerciseAdded` or `SetAdded`. Becomes `SetLog.id`.

Set numbers in the UI and in `SetLog.setNumber` are derived from the order of the sets.

### Entry types

| Entry type | Payload |
|---|---|
| `WorkoutStarted` | `planId?`, `planName?` (both `null` for a free workout), rest values and a **full snapshot of the exercises**: the `planUpdateMode` setting, and per exercise a new `sessionExerciseId`, `planItemId`, `exerciseId`, name, type, weight step, settings, note, rest values, and per set a new `setId`, `planItemSetId`, target |
| `SetValuesChanged` | `setId`, new `SetValues` (the +/- buttons); see "+/- rule" below |
| `SetCompleted` | `setId`, actual `SetValues`, `heartRate?` |
| `SetAdded` | `sessionExerciseId`, new `setId`, target (copy of the last set) |
| `SetRemoved` | `setId`; only sets that are not done yet |
| `ExerciseAdded` | new `sessionExerciseId`, `exerciseId`, name, type, weight step, settings (the exercise's defaults), position, sets with new `setId`s and targets (default sets × reps, weight from last session or 0) |
| `RestExtended` | `seconds` (+30) |
| `RestSkipped` | – |
| `ExerciseSkipped` | `sessionExerciseId`; final for this workout ("Skip today") |
| `ExercisePostponed` | `sessionExerciseId` ("Machine taken"); see "Postponed exercises" below |
| `ExercisesReordered` | new order of the remaining `sessionExerciseId`s; the first one becomes the current exercise |
| `WorkoutPaused` / `WorkoutResumed` | – |
| `WorkoutEnded` | `auto: Boolean` (`true` = ended automatically, see below) |
| `PlanUpdateDecided` | `sessionExerciseId`, `apply: Boolean`, `auto: Boolean` (`true` = decided by the setting, not by the user); see "Plan updates" in §7 |
| `WeightIncreaseDecided` | `sessionExerciseId`, `apply: Boolean`; see "Weight increase" in §7 |
| `HeartRateRecorded` | list of `time`, `bpm`: what the watch measured since the last entry, averaged per 5 s. Written every minute and right before `WorkoutEnded`. Not a user action, so it does not delay the automatic end; also accepted after the end |
| `WorkoutDiscarded` | – (nothing is stored in history) |

Why the snapshot in `WorkoutStarted`:
- Both devices compute the same state even if their plan copies differ (e.g. the watch has an old copy, or the plan is edited during the workout).
- Ids are created once, so entries from both devices refer to the same exercises and sets. Exercise ids alone are not enough because an exercise can appear twice in a plan.

### +/- rule
A `SetValuesChanged` entry is applied to the changed set **and** to the following sets of the same exercise that are not done yet and had the same value as the changed set before the change. Each field (weight, reps, duration, …) is compared on its own.

| Before | Change | After |
|---|---|---|
| 35 / 35 / 35 kg | set 1 → 37.5 | 37.5 / 37.5 / 37.5 kg |
| 30 / 40 / 45 kg (pyramid) | set 1 → 32.5 | 32.5 / 40 / 45 kg |
| 35 kg × 10 / 10 / 10 | set 2 reps → 8 | 10 / 8 / 8 (set 1 is done and stays) |

The rule lives in the fold, so the entry stores only what the user changed and both devices compute the same result.

### Postponed exercises
"Machine taken" postpones the current exercise; the next one in line that is not postponed comes first. As soon as an exercise is finished, all postponed ones are open again, because their machines may be free by now. If every open exercise was postponed, the round starts again with the first one.

| Exercises A, B, C | Current |
|---|---|
| A taken | B |
| B taken | C |
| C finished | A |
| A still taken | B |

"Save to plan?" is not asked for a postponed exercise: the user comes back to it.

### Free workout
A workout can start without a plan: `WorkoutStarted` has no plan and an empty exercise list; exercises are added with `ExerciseAdded`. Rest values come from the settings. Plan updates are not offered for free workouts.

### Automatic end
A workout without a new journal entry for **3 hours** is ended automatically. The device that notices it (on app start or via the foreground service) writes `WorkoutEnded` with `auto = true` and a timestamp **1 ms after the last entry** (so it sorts after it), so the session duration does not include the forgotten time.

The rest timer is not stored: it is derived from the timestamp of the last `SetCompleted` plus the rest values and `RestExtended` / `RestSkipped` entries.

## 7. History entities

Written by the phone **once**, in one transaction, when it has the `WorkoutEnded` entry and the complete journal of the session. Built from the merged journal, never edited by the running workout.

### `Session`
| Field | Type | Notes |
|---|---|---|
| `id` | UUID | Same as `WorkoutJournalEntry.sessionId` |
| `planId` | UUID? | `null` = free workout (no plan) |
| `planName` | String? | Snapshot, so history shows the name at that time. `null` = free workout (UI shows "Free workout") |
| `startedOn` | `Device` | |
| `startedAt` / `endedAt` | Long | |
| `pausedDurationSec` | Int | Total pause time; active duration = end − start − pause |
| `avgHeartRate` | Int? | Average of the samples; `null` = nothing measured |
| `restingKcal` | Double? | Calories at rest during the training time, see "Calories"; `null` = body weight unknown |
| `bodyWeightG` | Int? | The user's weight at that time, basis of the estimate |
| `heartRateSamples` | List&lt;HeartRateSample&gt; | `time`, `bpm`, one per 5 s. Own table `heart_rate_sample`, loaded only for the detail view and the backup |

### `SessionExercise`
| Field | Type | Notes |
|---|---|---|
| `id` | UUID | The `sessionExerciseId` from the journal |
| `sessionId` | UUID | |
| `exerciseId` | UUID | |
| `planItemId` | UUID? | `null` = added during the workout (or the plan item no longer exists) |
| `position` | Int | Actual order (after reordering) |
| `skipped` | Boolean | |
| `settings` | List&lt;ExerciseSetting&gt; | Snapshot |
| `note` | String? | Snapshot of `PlanItem.note` |

### `SetLog`
One row per set that existed at the end of the workout. Removed sets are not stored.

| Field | Type | Notes |
|---|---|---|
| `id` | UUID | The `setId` from the journal |
| `sessionExerciseId` | UUID | |
| `planItemSetId` | UUID? | `null` = added during the workout |
| `setNumber` | Int | 1-based order within the exercise |
| `target` | SetValues | Target at the start (from the plan, or the values the set was added with). Not changed by +/- |
| `actual` | SetValues? | `null` = set not done (counts towards "17 of 18 sets") |
| `completedAt` | Long? | |
| `heartRate` | Int? | 🔵 |
| `activeKcal` | Double? | Active calories of a done set, without the resting part |

Derived values, **not stored**: duration, total volume (Σ weight × reps of done strength sets), sets done / planned, personal records, "last time's results" (query on `SetLog` by exercise).

### Calories
A rough estimate, calculated once when the session is built, so a later change of the body data does not change old workouts. Stored per set; totals per exercise and workout are derived. Shown on the phone only.

- **Active, strength:** 3.5 MET × 2 minutes per done set, minus the resting part = 0.083 kcal per kg body weight. Per set and not per minute, because the measured time contains unplanned breaks, and longer rests hardly change what the same sets burn. Timed sets (plank) count 2.8 MET.
- **Active, cardio:** (MET − 1) × kg × hours of the set. Treadmill: by speed and incline. Other machines: a range from moderate to vigorous; the heart rate during the set (50–85 % of 208 − 0.7 × age) picks the value, without it the moderate one counts.
- **At rest:** Mifflin-St Jeor from weight, height, age and sex; 1 kcal per kg and hour if one of them is unknown. For the training time without pauses.
- MET values: 2024 Compendium of Physical Activities (pacompendium.com).

### Plan updates ("Save to plan?")
Changes made during a workout (weight, reps, added / removed sets, added exercises) are **not** automatically part of the plan. The user decides per exercise whether the next workout should use them, because a change can be a one-time test or real progress.

**What counts as a change** (per `SessionExercise`, compared with its plan item):

| Difference | Detected by | Applied as |
|---|---|---|
| Changed values | `SetLog.actual` ≠ `SetLog.target` (done sets only) | Overwrite `PlanItemSet.target` |
| Added set | `SetLog.planItemSetId == null` | New `PlanItemSet` |
| Removed set | `PlanItemSet` without a matching `SetLog` | Delete `PlanItemSet` |
| Added exercise | `SessionExercise.planItemId == null` | New `PlanItem` with its sets |

**When the decision is made** depends on the setting `planUpdateMode`:

| Mode | Behavior |
|---|---|
| `ASK` (default) | When the user leaves an exercise that has changes (last set done, skipped after some sets, or moved on), a short question appears on the device in use: "Save to plan? 35 → 37.5 kg" with **Yes / No**. All changes of the exercise are accepted or declined together. |
| `ALWAYS` | Every change is applied, no question. |
| `NEVER` | The plan is never changed by a workout, no question. |

- The answer is stored as a `PlanUpdateDecided` journal entry (with `auto = true` in `ALWAYS` / `NEVER` mode), so phone and watch stay in sync and the question is not asked twice.
- Exercises still undecided when the workout ends (ended early) are listed on the workout-end screen (mockup phone-05); the session is stored when the user confirms there. After an automatic end, an end on the watch, or when the app is closed before confirming, they count as "No".
- **The plan is changed only by the phone**, when it builds the session at the end, because the phone owns the plan. A plan item or set that was deleted on the phone in the meantime is skipped. A new workout started on the watch before syncing still uses the old plan.
- The mode is snapshotted in `WorkoutStarted`, so both devices behave the same even if the setting changes during a workout.
- Not offered for free workouts. The session itself is never changed by a plan update.

### Weight increase ("More weight next time?")
Progressive overload: when a finished exercise has reached the target, the user is asked whether its weights should be one step higher in the next workout. The running workout is not changed; the number of sets and reps stays the same.

- **Target reached:** at least `defaultSets` done sets with at least `defaultReps` reps and a weight above 0. The target is snapshotted in `WorkoutStarted` (`increaseTarget`, `null` = switched off).
- **Yes** raises every set of the plan item by the exercise's weight step (for an assisted pull-up, less weight is harder, so it is lowered). Applied by the phone at the end, after "Save to plan?", whose question therefore comes first. No answer = no.
- Independent of `planUpdateMode`. Not offered for free workouts and exercises added during the workout.

## 8. Storage per device

| Data | Phone | Watch |
|---|---|---|
| Exercises, plans, items, sets | Room, read/write (source of truth) | Read-only `PlanCatalog` JSON file, replaced as a whole on every sync |
| `WorkoutJournalEntry` | Room, while running; deleted once the session is stored | Room, until the phone confirms the session; then deleted |
| `Session`, `SessionExercise`, `SetLog` | Room, permanent | – (not needed; the watch only sends its journal) |
| Settings | DataStore | DataStore (own values) |

Simplification compared to plan.md: the watch never builds history entities. It only stores and sends journal entries; the phone is the only place where `Session` rows are created.

**Watch copy of plans:** since it is read-only and always replaced as a whole, it is stored as one serialized `PlanCatalog` JSON file (exercises + plans with items and sets) instead of Room tables (D9). The watch also needs all exercises (not only those in plans) so it can add exercises during a workout.

### Settings (DataStore, not entities)
`weightStepDefaultG`, `defaultSets`, `defaultReps`, `restBetweenSetsSec`, `restBetweenExercisesSec`, `restEndVibration`, `askWeightIncrease`, `planUpdateMode` (`ASK` / `ALWAYS` / `NEVER`), `keepScreenOn`, `heartRateEnabled`, `language`, body data (`bodyWeightG`, `bodyHeightCm`, `bodyBirthYear`, `bodySex`; all optional). Values from plan.md §4. They only provide defaults for new exercises and plans; existing data keeps its own values. Exception: settings that must behave the same on both devices (`planUpdateMode`, the target, `askWeightIncrease`, `restEndVibration`, `heartRateEnabled`) are set on the phone and sent to the watch with the `PlanCatalog`.

### Backup / export JSON
```json
{
  "schemaVersion": 1,
  "exportedAt": 1765400000000,
  "exercises": [ { "id": "…", "customName": "Leg press", "type": "STRENGTH", "weightStepG": 2500, "defaultSettings": [ { "key": "Seat position", "value": "6" } ], "archived": false } ],
  "plans": [ { "id": "…", "name": "Plan A", "items": [ { "exerciseId": "…", "settings": [], "sets": [ { "setNumber": 1, "target": { "type": "strength", "weightG": 30000, "reps": 15 } } ] } ] } ],
  "sessions": [ { "id": "…", "planName": "Plan A", "exercises": [ { "exerciseId": "…", "sets": [ { "setNumber": 1, "target": { … }, "actual": { … } } ] } ] } ]
}
```
Nested (aggregates instead of tables), uses the `:shared` domain classes directly. Journal entries and settings are not part of the backup, except the body data (`body`).

## 9. Decisions

| # | Topic | Decision |
|---|---|---|
| D1 | Settings per set? | No. Settings (seat, back rest, …) are per exercise; only set values (weight, reps, duration, …) differ per set. |
| D2 | Machine vs. exercise | One entity `Exercise`, named so in code and UI. No separate machine entity. |
| D3 | +/- during a workout | Also changes the following not-done sets that had the same value (see §6 "+/- rule"). |
| D4 | Change the workout while it runs | Sets can be added and removed; exercises can be added. Stable `setId` / `sessionExerciseId` in the journal; plan updates also cover added / removed sets and added exercises. |
| D5 | Rest per exercise | In the MVP: plan-level rest values, each plan item can override them (`PlanItem.restBetweenSetsSec`, `restAfterExerciseSec`). |
| D6 | Free workout (no plan) | In the MVP. `Session.planId` / `planName` are `null`; exercises are added during the workout. |
| D7 | Forgotten workouts | Ended automatically after 3 h without journal entries; end time = last entry. |
| D8 | Cardio free text | Per plan item, in `PlanItem.note` (snapshot in `SessionExercise.note`). Not part of the set values. |
| D9 | Watch copy of plans | One `PlanCatalog` JSON file on the watch, no Room tables for setup data. |
| D10 | Weight type | `Int` grams everywhere (domain, Room, JSON); converted to kg only in the UI. |
| D11 | Journal after the session is built | Deleted on both devices once the phone has stored the session. |
| D12 | Plan updates from a workout | The user decides per exercise, right after leaving it ("Save to plan?"). Setting `planUpdateMode`: ask (default), always, never. Applied by the phone at the end (see §7 "Plan updates"). |
| D13 | Dependency injection | Manual wiring (one `AppContainer` per app), no DI framework. |
| D14 | Heart rate | Stored in the workout journal in batches, so it uses the same offline sync as everything else. |
