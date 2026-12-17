# Gym Buddy – Predefined Exercise Catalog

Status: **draft for review**. Implemented in milestone 2 as drafted here (`ExerciseCatalog` in `:shared`); the review can still change it.

The catalog is a list in code (`PredefinedExercise`, see [data-model.md §5](data-model.md#exercise)), not database rows. Picking an entry creates a normal `Exercise` with its `nameKey`, its type and the typical settings as `defaultSettings` (keys only, empty values). The user can always enter a free-text exercise instead.

Columns:
- **Key**: stored as `Exercise.nameKey` in the database; must never change.
- **Settings**: typical setting keys, prefilled as empty `defaultSettings`. The user can rename, add or remove them.

## Machines (strength)

| Key | English | Deutsch | Settings (EN / DE) |
|---|---|---|---|
| `leg_press` | Leg press | Beinpresse | Seat position / Sitzposition · Foot position / Fußposition |
| `leg_extension` | Leg extension | Beinstrecker | Seat position / Sitzposition · Back rest / Rückenlehne · Leg pad / Beinpolster |
| `seated_leg_curl` | Seated leg curl | Beinbeuger sitzend | Back rest / Rückenlehne · Leg pad / Beinpolster |
| `lying_leg_curl` | Lying leg curl | Beinbeuger liegend | Leg pad / Beinpolster |
| `hip_abduction` | Hip abduction | Abduktor | Seat position / Sitzposition · Start position / Startposition |
| `hip_adduction` | Hip adduction | Adduktor | Seat position / Sitzposition · Start position / Startposition |
| `calf_raise` | Calf raise | Wadenheben | Shoulder pad / Schulterpolster |
| `glute_kickback` | Glute kickback | Gesäßmaschine | Chest pad / Brustpolster |
| `chest_press` | Chest press | Brustpresse | Seat height / Sitzhöhe · Handles / Griffe |
| `butterfly` | Butterfly | Butterfly | Seat height / Sitzhöhe · Handles / Griffe |
| `reverse_butterfly` | Reverse butterfly | Butterfly reverse | Seat height / Sitzhöhe · Handles / Griffe |
| `shoulder_press` | Shoulder press | Schulterpresse | Seat height / Sitzhöhe |
| `lateral_raise_machine` | Lateral raise machine | Seitheben (Maschine) | Seat height / Sitzhöhe |
| `lat_pulldown` | Lat pulldown | Latzug | Thigh pad / Oberschenkelpolster · Grip / Griff |
| `seated_row` | Seated row | Rudern sitzend | Seat height / Sitzhöhe · Chest pad / Brustpolster |
| `cable_row` | Cable row | Rudern am Kabelzug | Grip / Griff |
| `back_extension` | Back extension | Rückenstrecker | Seat position / Sitzposition · Back pad / Rückenpolster |
| `ab_crunch_machine` | Ab crunch machine | Bauchmaschine | Seat height / Sitzhöhe |
| `torso_rotation` | Torso rotation | Rumpfrotation | Seat height / Sitzhöhe · Start position / Startposition |
| `biceps_curl_machine` | Biceps curl machine | Bizepsmaschine | Seat height / Sitzhöhe |
| `triceps_machine` | Triceps machine | Trizepsmaschine | Seat height / Sitzhöhe |
| `triceps_pushdown` | Triceps pushdown (cable) | Trizepsdrücken am Kabelzug | Grip / Griff |
| `assisted_pull_up` | Assisted pull-up | Klimmzug mit Unterstützung | Knee pad / Kniepolster |
| `smith_machine_squat` | Smith machine squat | Kniebeuge an der Multipresse | Bar height / Stangenhöhe |

## Free weights (strength)

| Key | English | Deutsch | Settings (EN / DE) |
|---|---|---|---|
| `bench_press` | Bench press | Bankdrücken | Bench angle / Bankneigung |
| `barbell_squat` | Barbell squat | Kniebeuge mit Langhantel | Rack height / Ablagehöhe |
| `deadlift` | Deadlift | Kreuzheben | – |
| `dumbbell_curl` | Dumbbell curl | Bizepscurl mit Kurzhanteln | – |
| `dumbbell_shoulder_press` | Dumbbell shoulder press | Schulterdrücken mit Kurzhanteln | Bench angle / Bankneigung |
| `dumbbell_row` | One-arm dumbbell row | Einarmiges Kurzhantelrudern | – |
| `lunges` | Lunges | Ausfallschritte | – |

## Body weight (strength)

Weight = additional weight; 0 = body weight only.

| Key | English | Deutsch | Settings |
|---|---|---|---|
| `push_up` | Push-up | Liegestütz | – |
| `pull_up` | Pull-up | Klimmzug | – |
| `dips` | Dips | Dips | – |
| `crunch` | Crunch | Crunch | – |

## Timed

| Key | English | Deutsch | Settings |
|---|---|---|---|
| `plank` | Plank | Unterarmstütz (Plank) | – |
| `side_plank` | Side plank | Seitstütz | – |
| `wall_sit` | Wall sit | Wandsitzen | – |

## Cardio

The program or level goes into the plan item's note (data-model.md D8), e.g. "Hill, level 8".

| Key | English | Deutsch | Settings |
|---|---|---|---|
| `treadmill` | Treadmill | Laufband | – |
| `cross_trainer` | Cross trainer | Crosstrainer | – |
| `exercise_bike` | Exercise bike | Fahrradergometer | Seat height / Sitzhöhe |
| `recumbent_bike` | Recumbent bike | Liegeergometer | Seat position / Sitzposition |
| `rowing_machine` | Rowing machine | Rudergerät | Damper / Luftklappe |
| `stair_climber` | Stair climber | Stepper | – |

## Default exercises

On the first start the app creates the most common ones as exercises (`ExerciseCatalog.defaults`): leg press, leg extension, seated leg curl, hip abduction, hip adduction, calf raise, chest press, butterfly, reverse butterfly, shoulder press, lat pulldown, seated row, back extension, ab crunch machine, biceps curl machine, triceps pushdown, bench press, dumbbell curl, plank, treadmill, cross trainer, exercise bike, rowing machine. If there are exercises already, nothing is added; a button in the exercise list offers the missing ones.

## Open points for the review

1. **Is the list complete and are the names right?** Especially the German names should match what you know from your gym.
2. **Where do the translated names live?** Both apps need them, but string resources cannot be shared through `:shared` (plain Kotlin, no Android). Implemented as proposed: the catalog in `:shared` holds the English and German name per entry, so there is one place to edit. Alternative: string resources duplicated in `:app` and `:wear`.
3. **Setting keys in which language?** Implemented as proposed: they are filled in the app's language when the exercise is created and are plain text afterwards (they are user data, not translated later).
4. **Assisted pull-up:** the weight is the assistance (more weight = easier). Fine for now, or should it get a note in the UI?
5. **Weight step:** all entries use the default step from the settings (2.5 kg). Should dumbbells start with 2 kg or machines with 5 kg?
