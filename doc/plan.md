# Gym Buddy – Project Plan

An Android phone app plus a Wear OS app for running gym workouts from the wrist. The phone is where plans are set up and data is stored. Workouts run on the watch or on the phone alone. An optional bridge transfers results into the FitX app.

Repository: https://github.com/tfassbender/gym_buddy

**Priority legend:** 🟢 needed (MVP) · 🔵 planned (after MVP) · ⚪ optional

---

## 1. Goals and scope

- Run a full workout from the watch: current exercise, sets, reps, weight, rest timer, next machine.
- Set up plans, machines and settings comfortably on the phone.
- Work completely offline. The watch can run a workout without the phone nearby.
- Develop for local testing first. Play Store release is optional and comes last.

## 2. Phone app features

### Machines / exercises
- 🟢 Pick from a predefined list (Laufband, Beinpresse, Brustpresse, …) or enter free text.
- 🟢 Exercise types with matching fields:
  - **Strength:** sets, reps, weight
  - **Cardio:** duration, speed, incline, distance, plus free text
  - **Timed:** duration per set (e.g. plank)
- 🟢 Machine settings as free key/value pairs (seat height, back rest, …).
- 🟢 Weight step per machine (configurable, default 2.5 kg).
- 🔵 Info text per machine, shown when selected.
- 🔵 Machine number or location in the gym, if the studio labels machines.
- ⚪ Photo per machine (own photo; FitX images only in the personal build, see §7).

### Plans
- 🟢 Multiple plans (e.g. plan A / plan B), each an ordered list of exercises.
- 🟢 Per exercise: target sets, reps (or duration), weight, settings.
- 🟢 Rest between sets (configurable, with a default).
- 🟢 Rest between exercises (configurable, with a default, can be switched off).
- 🟢 Quick access to raise weight and change reps per exercise. This must be one or two taps.
- 🔵 Weight per set (warm-up sets, drop sets).
- 🔵 Note per exercise.

### Workouts and history
- 🟢 Start, pause and end a workout; track total duration. Workouts also run on the phone alone, without the watch.
- 🟢 Session log stored separately from the plan (what was actually done).
- 🟢 At the end: "Apply changes to plan?" per changed exercise (to be tested).
- 🟢 Workout history.
- 🔵 Show last time's results next to today's targets.
- 🔵 Workout summary: duration, total volume, personal records, average heart rate.
- 🔵 Progress charts per exercise.

### Data
- 🟢 Local database as the single source of truth.
- 🟢 Backup and restore (JSON file).
- 🔵 Export (JSON and CSV). The JSON format doubles as the future server format.
- ⚪ Sync to an own server (separate future project).
- ⚪ Health Connect: write finished workouts.

## 3. Watch app features

- 🟢 Current exercise: machine, set x of y, reps, weight, settings.
- 🟢 Change reps and weight with +/- buttons (using the machine's weight step).
- 🟢 Finish set → rest timer starts automatically, with "+30 s" and "skip".
- 🟢 Vibration when the rest ends, plus a short warning vibration before (default 10 s).
- 🟢 After the last set: show the next machine ("next: Beinpresse"). Skip or reorder if a machine is taken.
- 🟢 Pause and end the workout.
- 🟢 Works without the phone: starts workouts from the last synced plans and syncs results back later.
- 🟢 Recovery: the running workout is saved after every set and restored if the app is closed or the watch restarts.
- 🟢 Ongoing Activity (icon on the watch face during a workout; one tap back into the app).
- 🔵 Screen stays on during a workout (setting, default off).
- 🔵 Heart rate via Health Services (live and average).
- 🔵 Protection against accidental touches.
- ⚪ Tile: "Start plan A / B" and the last workout.
- ⚪ Complication: rest timer on the watch face.
- ⚪ Rotary input (crown or bezel) to change values. The current test watch has neither, so this is hard to test.

## 4. Settings and defaults

All values are configurable; these are the defaults.

| Setting | Default |
|---|---|
| Units | kg only (no lbs support) |
| Weight step per machine | 2.5 kg |
| Default sets × reps | 3 × 12 |
| Rest between sets | 90 s |
| Rest between exercises | 120 s (can be switched off) |
| Warning vibration before rest ends | 10 s |
| Screen stays on during workout | off |
| Heart rate tracking | on (if supported) |
| Language | system language (German / English) |

## 5. Architecture

- **Language and UI:** Kotlin, Jetpack Compose (phone), Compose for Wear OS (watch). Dark theme in black and orange, simpler on the watch.
- **Modules:**
  - `:app`: phone app
  - `:wear`: watch app
  - `:shared`: data models, serialization, sync messages, export format
- **Target devices:** Android 12+ phones (minSdk 31); Wear OS 3+ watches (minSdk 30). Test watch: Samsung Galaxy Watch 9 (40 mm, small round screen).
- **Storage:**
  - **Room** (SQLite) in the app's private storage holds machines, plans, sessions and history. It is deleted when the app is uninstalled, which is why backup/restore is part of the MVP.
  - **DataStore** holds settings (key/value), separately on each device.
  - **JSON files** (kotlinx.serialization) for backup, restore and export.
  - The phone database holds everything permanently. The watch database holds a read-only copy of plans and machines, plus its recorded sessions until the phone confirms them.
- **Layers:**
  - `:shared` domain: plain Kotlin data classes without Android dependencies; also the JSON and sync formats. Tested with JUnit5.
  - `data/`: Room entities, DAOs and repositories that map between entities and domain classes.
  - `ui/`: Compose screens and ViewModels; ViewModels only talk to repositories.
- **Phone ↔ watch:** Wearable Data Layer API.
  - The **phone owns all data**. The watch keeps a read-only copy of plans and machines.
  - The watch records sessions locally and sends them to the phone, which stores them permanently. Watch copies are removed after the phone confirms.
  - A plan change during a running workout applies from the next workout.
- **Watch background work:** foreground service for the running workout and rest timer.
- **i18n:** all text in string resources from day one (German and English).
- **Build variants:**
  - `personal`: includes the FitX bridge, installed locally only.
  - `play`: no FitX bridge, no FitX content.
  - Defined identically in `:app` and `:wear` (same applicationId and suffixes, same signing key); otherwise the Data Layer cannot connect the two apps.
- **Naming and setup** (same as `shopping_list_android`):
  - applicationId / namespace `com.tfassbender.gymbuddy`; debug builds use the suffix `.debug` and the name "Gym Buddy (Debug)".
  - Gradle Kotlin DSL with a version catalog; packages `data/`, `domain/`, `ui/`.
  - minSdk 31 (phone), 30 (Wear OS 3).
  - Release signing from `signing/keystore.properties` (gitignored).
- **Workout engine:** the workout logic (sets, rests, next exercise) lives in `:shared` and is used by both apps; only the UI differs.
- **Running sessions:** each device runs its own sessions. No live mirroring between phone and watch during a workout (MVP).
- **Testing:** JUnit5 for JVM unit tests (mannodermaus plugin); instrumented tests (Room, UI) use the Android standard (JUnit4).

### Data model
Rules:
- **IDs are UUIDs**, because the watch creates sessions offline (and a server sync may follow).
- **Weights are always stored in kg.**
- **Archive instead of delete** for machines and plans (`archived` flag), so history stays intact.
- **Machine settings** are stored as a JSON column: an ordered list of `{key, value}` pairs.
- **A plan item gets a full copy** of the machine's default settings when it is added. Later changes to the machine's defaults do not affect existing plans.
- **Sessions snapshot their targets**, so history and "Apply changes to plan?" do not depend on the current plan.
- **Predefined machines** carry a string resource key for their name (translated); custom machines use free text.

Entities (first draft):
- `Machine`: id, nameKey / customName, type (strength / cardio / timed), description, photo, weightStep, defaultSettings (JSON), archived
- `Plan`: id, name, position, archived
- `PlanItem`: id, plan, machine, position, targetSets, targetReps / targetDuration, targetWeight, cardio targets (speed, incline, distance), settings (JSON), restBetweenSets, restAfterExercise, note
- `Session`: id, plan, device (phone / watch), start, end, pausedDuration, status, avgHeartRate
- `SessionExercise`: id, session, machine, position, skipped, target snapshot (sets, reps / duration, weight, cardio targets, settings)
- `SetLog`: id, sessionExercise, setNumber, weight, reps / duration, cardio values (speed, incline, distance), completedAt, heartRate

## 6. Milestones

1. **Foundation:** project setup, modules, theme, i18n, data model, Room.
2. **Phone MVP:** machines, plans, settings, defaults.
3. **Sync:** plans phone → watch, sessions watch → phone.
4. **Watch MVP:** run a workout, rest timer, vibration, next machine, pause/end, recovery, Ongoing Activity.
5. **Workout end:** "Apply changes to plan?", history, backup/restore.
6. **v1 polish:** last time's results, summary, charts, export, heart rate, screen-on setting.
7. **FitX bridge (personal build):** inspect FitX screens (`adb shell uiautomator dump`), then plan import and result autofill via an Accessibility Service.
8. **Optional:** tile, complication, rotary input, Health Connect, machine photos, server sync.
9. **Optional Play release:** own app name and descriptions, privacy policy, tip purchase via Play Billing (check the current Play policy first).

## 7. FitX bridge (personal build only)

- Accessibility Service in the phone app.
- **Import:** read plan, machine info and (if possible) images from the FitX screens.
- **Export:** fill finished workout results into FitX's input fields.
- **Fallback:** copy results as formatted text.
- **Risk:** FitX app updates can break the bridge at any time. The rest of the app does not depend on it.
- **Not for Play:** Play policy restricts Accessibility Services, and FitX content and branding belong to FitX.

## 8. Open questions

- Which input options does the Galaxy Watch 9 offer (rotary input, buttons)? Check before planning rotary support.
- Does "Apply changes to plan?" work well in practice? (To be tested.)
- How well are FitX's input fields exposed to accessibility? (Decides how feasible the bridge is.)
