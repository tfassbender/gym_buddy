# Gym Buddy – Android

An Android phone app plus a Wear OS app for running gym workouts. Set up exercises and training plans on the phone, then run the workout from your wrist: sets, reps, weight, rest timer with vibration, and the next exercise. Workouts can be started on either device and are mirrored live between phone and watch, and everything works offline.

## Status

In development. The project has not been set up yet; see the [project plan](doc/plan.md) for the features and milestones.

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
- Modules: `:app` (phone), `:wear` (watch), `:shared` (domain model, sync and export formats)
- Minimum versions: Android 12 (phone), Wear OS 3 (watch)

## Documentation

- [Project plan](doc/plan.md): features, architecture, data model and milestones
- [Data model](doc/data-model.md): entities, workout events, storage per device
- [UI mockups](doc/mockups/): phone and watch screens
