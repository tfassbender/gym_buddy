# Gym Buddy – Android

An Android phone app plus a Wear OS app for running gym workouts. Set up exercises and training plans on the phone, then run the workout from your wrist: sets, reps, weight, rest timer with vibration, and the next exercise. Workouts can be started on either device and are mirrored live between phone and watch, and everything works offline.

## Status

In development: milestones 1 (foundation), 2 (phone MVP: exercises, plans with per-set targets, settings) 3 (workout engine and running a workout on the phone), 4 (phone ↔ watch sync, not yet tested on paired devices), 5 (watch app) and 6 (save to plan, history, backup/restore) are done.

Debug builds of the watch app offer a "Load demo plan" button while no plans are synced, so the watch screens can be tried without a paired phone. See the [project plan](doc/plan.md) for the features and milestones.

## Features (planned)

- Exercises: strength, cardio and timed, with settings (seat height, …) and a weight step per exercise.
- Multiple training plans with weight and reps per set, and rest times.
- Run workouts on the watch or the phone, mirrored live while both are connected: rest timer, warning vibration, skip or reorder exercises.
- The watch app stays in the foreground during a workout, even after the screen turns off.
- Works without the phone nearby: the watch syncs its results to the phone later.
- Workout history, backup and restore (JSON).
- German and English.

## Tech stack

- Kotlin, Jetpack Compose (phone), Compose for Wear OS (watch)
- Room (database), DataStore (settings), kotlinx.serialization (JSON)
- Wearable Data Layer API for phone ↔ watch sync
- Modules: `:app` (phone), `:wear` (watch), `:shared` (domain model, workout engine, sync and export formats), `:sync` (journal storage and Data Layer sync, used by both apps)
- Minimum versions: Android 12 (phone), Wear OS 3 (watch)

## Build and run

- Open the project in Android Studio, or build from the command line: `./gradlew assembleDebug`
- Unit tests (domain model, JUnit5): `./gradlew :shared:test`
- Database tests (need a running emulator or device): `./gradlew :app:connectedPersonalDebugAndroidTest`
- Emulators matching the test devices: `Galaxy_A54_API_36` (phone, Android 16 with Play Store) and `Galaxy_Watch9_40mm_API_36` (Wear OS 6.1, 432 × 432 round). Pair them with Android Studio's Device Pairing Assistant (Tools → Device Pairing); the phone needs a Google account and the Wear OS companion app.
- Build variants: `personal` (with the FitX bridge, local only) and `play`; debug builds are installed as "Gym Buddy (Debug)" next to the release app.

## Documentation

- [Project plan](doc/plan.md): features, architecture, data model and milestones
- [Data model](doc/data-model.md): entities, workout events, storage per device
- [Exercise catalog](doc/exercise-catalog.md): predefined exercises (draft)
- [UI mockups](doc/mockups/): phone and watch screens
