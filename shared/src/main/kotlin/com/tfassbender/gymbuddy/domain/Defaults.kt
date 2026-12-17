package com.tfassbender.gymbuddy.domain

/** Default values from plan.md §4. The user can change them in the settings; these are the initial values. */
object Defaults {
    const val WEIGHT_STEP_G = 2_500
    const val SETS = 3
    const val REPS = 12
    const val REST_BETWEEN_SETS_SEC = 90
    const val REST_BETWEEN_EXERCISES_SEC = 120
    /** One vibration when a rest is over (no early warning). */
    const val REST_END_VIBRATION = true
    val PLAN_UPDATE_MODE = PlanUpdateMode.ASK
    const val ASK_WEIGHT_INCREASE = true
    const val KEEP_SCREEN_ON = false
    const val HEART_RATE_ENABLED = true

    /** A workout without a new journal entry for this long is ended automatically. */
    const val AUTO_END_AFTER_MS = 3L * 60 * 60 * 1000
}
