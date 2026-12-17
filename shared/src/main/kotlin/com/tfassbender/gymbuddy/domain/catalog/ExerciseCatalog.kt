package com.tfassbender.gymbuddy.domain.catalog

import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.ExerciseType.CARDIO
import com.tfassbender.gymbuddy.domain.ExerciseType.STRENGTH
import com.tfassbender.gymbuddy.domain.ExerciseType.TIMED

/** A text in the two app languages. Used for catalog names, which both apps need (see doc/exercise-catalog.md). */
data class LocalizedText(val en: String, val de: String) {
    fun get(language: String): String = if (language == "de") de else en
}

/** One entry of the predefined exercise list. [key] is stored as `Exercise.nameKey` and must never change. */
data class PredefinedExercise(
    val key: String,
    val name: LocalizedText,
    val type: ExerciseType,
    val settingKeys: List<LocalizedText> = emptyList(),
    /** The weight helps instead of resisting, so less weight is harder. */
    val weightIsAssistance: Boolean = false,
)

/** The predefined exercises (doc/exercise-catalog.md). Not stored in the database; it can change with app updates. */
object ExerciseCatalog {
    private val seatPosition = LocalizedText("Seat position", "Sitzposition")
    private val seatHeight = LocalizedText("Seat height", "Sitzhöhe")
    private val backRest = LocalizedText("Back rest", "Rückenlehne")
    private val legPad = LocalizedText("Leg pad", "Beinpolster")
    private val startPosition = LocalizedText("Start position", "Startposition")
    private val handles = LocalizedText("Handles", "Griffe")
    private val grip = LocalizedText("Grip", "Griff")
    private val chestPad = LocalizedText("Chest pad", "Brustpolster")
    private val benchAngle = LocalizedText("Bench angle", "Bankneigung")

    val all: List<PredefinedExercise> = listOf(
        // Machines
        strength("leg_press", "Leg press", "Beinpresse", seatPosition, LocalizedText("Foot position", "Fußposition")),
        strength("leg_extension", "Leg extension", "Beinstrecker", seatPosition, backRest, legPad),
        strength("seated_leg_curl", "Seated leg curl", "Beinbeuger sitzend", backRest, legPad),
        strength("lying_leg_curl", "Lying leg curl", "Beinbeuger liegend", legPad),
        strength("hip_abduction", "Hip abduction", "Abduktor", seatPosition, startPosition),
        strength("hip_adduction", "Hip adduction", "Adduktor", seatPosition, startPosition),
        strength("calf_raise", "Calf raise", "Wadenheben", LocalizedText("Shoulder pad", "Schulterpolster")),
        strength("glute_kickback", "Glute kickback", "Gesäßmaschine", chestPad),
        strength("chest_press", "Chest press", "Brustpresse", seatHeight, handles),
        strength("butterfly", "Butterfly", "Butterfly", seatHeight, handles),
        strength("reverse_butterfly", "Reverse butterfly", "Butterfly reverse", seatHeight, handles),
        strength("shoulder_press", "Shoulder press", "Schulterpresse", seatHeight),
        strength("lateral_raise_machine", "Lateral raise machine", "Seitheben (Maschine)", seatHeight),
        strength("lat_pulldown", "Lat pulldown", "Latzug", LocalizedText("Thigh pad", "Oberschenkelpolster"), grip),
        strength("seated_row", "Seated row", "Rudern sitzend", seatHeight, chestPad),
        strength("cable_row", "Cable row", "Rudern am Kabelzug", grip),
        strength("back_extension", "Back extension", "Rückenstrecker", seatPosition, LocalizedText("Back pad", "Rückenpolster")),
        strength("ab_crunch_machine", "Ab crunch machine", "Bauchmaschine", seatHeight),
        strength("torso_rotation", "Torso rotation", "Rumpfrotation", seatHeight, startPosition),
        strength("biceps_curl_machine", "Biceps curl machine", "Bizepsmaschine", seatHeight),
        strength("triceps_machine", "Triceps machine", "Trizepsmaschine", seatHeight),
        strength("triceps_pushdown", "Triceps pushdown (cable)", "Trizepsdrücken am Kabelzug", grip),
        strength("assisted_pull_up", "Assisted pull-up", "Klimmzug mit Unterstützung", LocalizedText("Knee pad", "Kniepolster")).copy(weightIsAssistance = true),
        strength("smith_machine_squat", "Smith machine squat", "Kniebeuge an der Multipresse", LocalizedText("Bar height", "Stangenhöhe")),
        // Free weights
        strength("bench_press", "Bench press", "Bankdrücken", benchAngle),
        strength("barbell_squat", "Barbell squat", "Kniebeuge mit Langhantel", LocalizedText("Rack height", "Ablagehöhe")),
        strength("deadlift", "Deadlift", "Kreuzheben"),
        strength("dumbbell_curl", "Dumbbell curl", "Bizepscurl mit Kurzhanteln"),
        strength("dumbbell_shoulder_press", "Dumbbell shoulder press", "Schulterdrücken mit Kurzhanteln", benchAngle),
        strength("dumbbell_row", "One-arm dumbbell row", "Einarmiges Kurzhantelrudern"),
        strength("lunges", "Lunges", "Ausfallschritte"),
        // Body weight (weight = additional weight)
        strength("push_up", "Push-up", "Liegestütz"),
        strength("pull_up", "Pull-up", "Klimmzug"),
        strength("dips", "Dips", "Dips"),
        strength("crunch", "Crunch", "Crunch"),
        // Timed
        PredefinedExercise("plank", LocalizedText("Plank", "Unterarmstütz (Plank)"), TIMED),
        PredefinedExercise("side_plank", LocalizedText("Side plank", "Seitstütz"), TIMED),
        PredefinedExercise("wall_sit", LocalizedText("Wall sit", "Wandsitzen"), TIMED),
        // Cardio
        PredefinedExercise("treadmill", LocalizedText("Treadmill", "Laufband"), CARDIO),
        PredefinedExercise("cross_trainer", LocalizedText("Cross trainer", "Crosstrainer"), CARDIO),
        PredefinedExercise("exercise_bike", LocalizedText("Exercise bike", "Fahrradergometer"), CARDIO, listOf(seatHeight)),
        PredefinedExercise("recumbent_bike", LocalizedText("Recumbent bike", "Liegeergometer"), CARDIO, listOf(seatPosition)),
        PredefinedExercise("rowing_machine", LocalizedText("Rowing machine", "Rudergerät"), CARDIO, listOf(LocalizedText("Damper", "Luftklappe"))),
        PredefinedExercise("stair_climber", LocalizedText("Stair climber", "Stepper"), CARDIO),
    )

    private val byKey: Map<String, PredefinedExercise> = all.associateBy { it.key }

    /** What most gyms have: created as exercises on the first start (doc/exercise-catalog.md "Default exercises"). */
    val defaults: List<PredefinedExercise> = listOf(
        "leg_press", "leg_extension", "seated_leg_curl", "hip_abduction", "hip_adduction", "calf_raise",
        "chest_press", "butterfly", "reverse_butterfly", "shoulder_press", "lat_pulldown", "seated_row",
        "back_extension", "ab_crunch_machine", "biceps_curl_machine", "triceps_pushdown",
        "bench_press", "dumbbell_curl", "plank",
        "treadmill", "cross_trainer", "exercise_bike", "rowing_machine",
    ).map(byKey::getValue)

    fun find(key: String): PredefinedExercise? = byKey[key]

    private fun strength(key: String, en: String, de: String, vararg settings: LocalizedText) =
        PredefinedExercise(key, LocalizedText(en, de), STRENGTH, settings.toList())
}
