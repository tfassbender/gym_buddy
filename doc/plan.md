# Gym Buddy – Project Plan

An Android phone app plus a Wear OS app for running gym workouts from the wrist. The phone is where plans are set up and data is stored. Workouts can be started and run on either device; when both are connected, everything is mirrored live. An optional bridge transfers results into the FitX app.

Repository: https://github.com/tfassbender/gym_buddy

UI mockups: screenshots in [`doc/mockups/`](mockups/) (design canvas: https://claude.ai/artifact/JpFJRbMBUzRPkghsxYCyN8). They are a starting point and will change in details.

**Priority legend:** 🟢 needed (MVP) · 🔵 planned (after MVP) · ⚪ optional

---

## 1. Goals and scope

- Run a full workout from the watch: current exercise, sets, reps, weight, rest timer, next exercise.
- Set up plans, exercises and settings comfortably on the phone.
- Start and run a workout on the phone or the watch. When both are connected, every action is mirrored live on the other device.
- Work completely offline. Each device can run a workout alone; they catch up when the connection is back.
- Develop for local testing first. Play Store release is optional and comes last.

## 2. Phone app features

### Exercises
- 🟢 Pick from a predefined list (Laufband, Beinpresse, Brustpresse, …) or enter free text.
- 🟢 Exercise types with matching fields:
  - **Strength:** sets, reps, weight
  - **Cardio:** duration, speed, incline, distance; free text (e.g. program) in the exercise note
  - **Timed:** duration per set (e.g. plank)
- 🟢 Exercise settings as free key/value pairs (seat height, back rest, …).
- 🟢 Weight step per exercise (configurable, default 2.5 kg).
- 🔵 Info text per exercise, shown when selected.
- 🔵 Machine number or location in the gym, if the studio labels its machines.
- ⚪ Photo per exercise (own photo; FitX images only in the personal build, see §7).

### Plans
- 🟢 Multiple plans (e.g. plan A / plan B), each an ordered list of exercises.
- 🟢 Targets are always defined **per set**: each set has its own weight and reps (or duration). This covers warm-up and drop sets. Sets can be added and removed per exercise.
- 🟢 Settings per exercise in a plan (copied from the exercise's defaults).
- 🟢 Rest between sets (configurable, with a default).
- 🟢 Rest between exercises (configurable, with a default, can be switched off).
- 🟢 Rest values per plan, with an optional override per exercise.
- 🟢 Quick access to raise weight and change reps per set (+/- buttons). This must be one or two taps.
- 🟢 Note per exercise (also used for cardio programs, e.g. "Hill, level 8").
- 🟢 Reorder plans, and the exercises of a plan, by drag and drop on the phone (or with "Move up" / "Move down" in the menu).

### Workouts and history
- 🟢 Start, pause and end a workout on the phone; track total duration. Works with or without the watch.
- 🟢 Free workout: start without a plan and add exercises as you go.
- 🟢 Add and remove sets, and add exercises, during a running workout.
- 🟢 Change the order of the upcoming exercises by drag and drop on the phone.
- 🟢 Workouts that were not ended are ended automatically after 3 hours without input.
- 🟢 Live mirroring: a workout started on the phone appears on the watch (and the other way round); every action on one device shows up on the other while they are connected.
- 🟢 Session log stored separately from the plan (what was actually done).
- 🟢 "Save to plan?": after each exercise with changes (weight, reps, sets), ask whether the plan should use them next time (yes / no). A setting can answer this automatically (always / never). Undecided exercises are shown at the end of the workout.
- 🟢 Workout history.
- 🟢 Estimated calories of a workout: active and at rest, with a graph per exercise. Needs the body weight in the settings; height, year of birth and sex are optional.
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

- 🟢 Current exercise: name, set x of y, reps, weight, settings.
- 🟢 Change reps and weight with +/- buttons (using the exercise's weight step).
- 🟢 Finish set → rest timer starts automatically, with "+30 s" and "skip".
- 🟢 Vibration when the rest ends, also with the screen off. The phone only vibrates if no connected watch runs the workout.
- 🟢 After an exercise with changes: "Save to plan?" with yes / no (unless the setting answers it).
- 🟢 After the last set: show the next exercise with its sets and machine settings. "Machine taken" does it later, "Skip today" leaves it out.
- 🟢 Tapping a plan shows its exercises with a "Start" button, so a wrong tap does not start a workout.
- 🟢 "More weight next time?" after an exercise that reached the target (can be switched off).
- 🟢 Pause and end the workout. Swiping back (or the back button) pauses instead of closing the app; the pause screen offers "End" (save or discard).
- 🟢 Mirrors a workout started on the phone, live while connected.
- 🟢 Works without the phone: starts workouts from the last synced plans and syncs results back later.
- 🟢 Recovery: the running workout is saved after every set and restored if the app is closed or the watch restarts.
- 🟢 Ongoing Activity (icon on the watch face during a workout; one tap back into the app).
- 🟢 Stays in the foreground during a workout: when the screen turns off (wrist down, timeout), waking the watch shows the app again directly, not the watch face. Many watch apps lose this, so it is a hard requirement. Implementation:
  - The Ongoing Activity keeps the app visible until the workout ends and stops the system from returning to the watch face after inactivity (Wear OS quality guideline WO-V4). On Wear OS 7+ a Live Update replaces it; Wear OS 6 and lower still need the Ongoing Activity.
  - Ambient mode support (`AmbientLifecycleObserver`): in ambient mode the app keeps showing a reduced, low-power screen (exercise, set, rest timer) instead of disappearing.
  - It is tied to the workout's foreground service: it starts with the workout and ends with it; without a running workout the normal system behavior applies.
- 🔵 Screen stays on during a workout (setting, default off).
- 🟢 Heart rate via Health Services, live and recorded for the history (average, lowest, highest and a graph on the phone).
- 🔵 Protection against accidental touches.
- ⚪ Tile: "Start plan A / B" and the last workout.
- ⚪ Complication: rest timer on the watch face.
- ⚪ Rotary input (crown or bezel) to change values. The current test watch has neither, so this is hard to test.

## 4. Settings and defaults

All values are configurable; these are the defaults.

| Setting | Default |
|---|---|
| Units | kg only (no lbs support) |
| Weight step per exercise | 2.5 kg |
| Target (sets × reps), also the default for new exercises | 3 × 12 |
| Ask to raise the weight when the target is reached | on |
| Rest between sets | 90 s |
| Rest between exercises | 120 s (can be switched off) |
| Warning vibration before rest ends | 10 s |
| Save workout changes to plan | ask (alternatives: always, never) |
| Screen stays on during workout | off |
| Heart rate tracking | on (if supported) |
| Language | system language (German / English) |

## 5. Architecture

- **Language and UI:** Kotlin, Jetpack Compose (phone), Compose for Wear OS (watch). Dark theme in black and orange, simpler on the watch.
- **Modules:**
  - `:app`: phone app
  - `:wear`: watch app
  - `:shared`: data models, serialization, sync messages, export format, workout engine (plain Kotlin)
  - `:sync`: Android library used by both apps: the workout journal (Room entity, DAO, logic) and the Data Layer sync
- **Target devices:** Android 12+ phones (minSdk 31); Wear OS 3+ watches (minSdk 30). Test watch: Samsung Galaxy Watch 9 (40 mm, small round screen).
- **Storage:**
  - **Room** (SQLite) in the app's private storage holds exercises, plans, sessions and history. It is deleted when the app is uninstalled, which is why backup/restore is part of the MVP.
  - **DataStore** holds settings (key/value), separately on each device.
  - **JSON files** (kotlinx.serialization) for backup, restore and export.
  - The phone database holds everything permanently. The watch holds a read-only copy of exercises and plans as one JSON file, plus the journal of its workouts (Room) until the phone confirms them.
- **Layers:**
  - `:shared` domain: plain Kotlin data classes without Android dependencies; also the JSON and sync formats. Tested with JUnit5.
  - `data/`: Room entities, DAOs and repositories that map between entities and domain classes.
  - `ui/`: Compose screens and ViewModels; ViewModels only talk to repositories.
- **Phone ↔ watch:** Wearable Data Layer API.
  - The **phone owns all data**. The watch keeps a read-only copy of plans and exercises.
  - Running workouts are mirrored live via workout events (see "Workout engine and live mirroring").
  - The phone stores every finished session permanently. Watch copies are removed after the phone confirms.
  - A plan change during a running workout applies from the next workout.
- **Background work during a workout:** a foreground service on each device keeps the running workout alive (ongoing notification with the rest countdown, vibration before and at the end of a rest, automatic end after 3 h). Phone: service type `specialUse`; watch: see the Ongoing Activity in §3.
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
- **Testing:** JUnit5 for JVM unit tests (mannodermaus plugin); instrumented tests (Room, UI) use the Android standard (JUnit4).

### Workout engine and live mirroring
- **Event-based:** every action in a workout is an event: workout started, set finished, weight or reps changed, rest skipped, +30 s, exercise skipped, exercises reordered, paused, resumed, ended.
- Each event carries a UUID, the session id, a timestamp and the device it came from.
- **The workout state is computed from the events** (a fold / reduce over the event list). This logic lives in `:shared`, is used by both apps (only the UI differs) and is tested with JUnit5.
- **Transport:** each entry is one *urgent* `DataClient` data item (`/journal/<sessionId>/<entryId>`). While connected it arrives immediately (live mirroring); while not connected each device keeps running on its own, and the Data Layer delivers the missing items after reconnecting (catch-up). Both devices sort by timestamp and rebuild the state. One mechanism instead of `MessageClient` + `DataClient`: urgent data items are fast enough for live mirroring and are delivered reliably.
- **Rest alerts:** while the watch runs a workout, it writes `/alerts/<sessionId>`. At the end of a rest the phone checks for it (and that a watch is connected) and then leaves the vibration to the watch.
- **Finished sessions:** when the phone has stored (or discarded) a session, it writes `/finished/<sessionId>`; both devices delete the journal and its data items. Late entries of a finished session are ignored.
- **Plans:** the phone writes the plan catalog to `/catalog` whenever plans, exercises or the plan update setting change.
- **Duplicates** are ignored by event id. **Conflicts** (both devices changed the same set while disconnected): the later event wins.
- **Recovery** after an app close or restart is the same mechanism: rebuild the state from the stored events.
- The phone remains the data owner: at the end it stores the final session built from the merged events.

### Data model
See [data-model.md](data-model.md) for the full concept (entities, workout journal, storage per device, decisions). Short version:
- Setup: `Exercise`, `Plan`, `PlanItem`, `PlanItemSet` (targets per set).
- Running workout: `WorkoutJournalEntry`, one persisted entry per user action.
- History: `Session`, `SessionExercise`, `SetLog`, built once by the phone from the journal.

## 6. Milestones

1. **Foundation:** project setup, modules, theme, i18n, data model, Room.
2. **Phone MVP:** exercises, plans (per-set targets), settings, defaults.
3. **Workout engine + phone workout:** event-based engine in `:shared`, run a workout on the phone, rest timer, recovery.
4. **Sync:** plans phone → watch, live mirroring of workout events, catch-up after reconnect, finished sessions → phone.
5. **Watch MVP:** run a workout, rest timer, vibration, next exercise, pause/end, Ongoing Activity, stays in the foreground when the screen turns off (ambient mode).
6. **Workout end:** "Save to plan?" (per exercise and at the end), history, backup/restore.
7. **v1 polish:** last time's results, summary, charts, export, heart rate, screen-on setting.
8. **FitX bridge (personal build):** inspect FitX screens (`adb shell uiautomator dump`), then plan import and result autofill via an Accessibility Service.
9. **Optional:** tile, complication, rotary input, Health Connect, exercise photos, server sync.
10. **Optional Play release:** own app name and descriptions, privacy policy, tip purchase via Play Billing (check the current Play policy first).

## 7. FitX bridge (personal build only)

- Accessibility Service in the phone app.
- **Import:** read plan, exercise info and (if possible) images from the FitX screens.
- **Export:** fill finished workout results into FitX's input fields.
- **Fallback:** copy results as formatted text.
- **Risk:** FitX app updates can break the bridge at any time. The rest of the app does not depend on it.
- **Not for Play:** Play policy restricts Accessibility Services, and FitX content and branding belong to FitX.

## 8. Open questions

- Which input options does the Galaxy Watch 9 offer (rotary input, buttons)? Check before planning rotary support.
- Does the Galaxy Watch 9 keep the app in front after the screen turns off with an Ongoing Activity / Live Update, independent of Samsung's "Show last app" setting? Test early in the watch MVP.
- Does "Save to plan?" after each exercise work well in practice, or is it too disruptive on the watch? (To be tested.)
- How well are FitX's input fields exposed to accessibility? (Decides how feasible the bridge is.)
