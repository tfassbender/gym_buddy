package com.tfassbender.gymbuddy.data.settings

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.tfassbender.gymbuddy.domain.AppSettings
import com.tfassbender.gymbuddy.domain.BodyData
import com.tfassbender.gymbuddy.domain.PlanUpdateMode
import com.tfassbender.gymbuddy.domain.Sex
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

/** The user settings in DataStore. Missing keys fall back to the defaults in [AppSettings]. */
class SettingsRepository(context: Context) {
    private val dataStore = context.settingsDataStore

    val settings: Flow<AppSettings> = dataStore.data.map { it.toSettings() }

    suspend fun current(): AppSettings = settings.first()

    /** Applies [change] to the current settings and stores the result. */
    suspend fun update(change: (AppSettings) -> AppSettings) {
        dataStore.edit { prefs -> prefs.write(change(prefs.toSettings())) }
    }

    /** Not a setting the user sees: the default exercises were added, or not needed, see DefaultExercises. */
    suspend fun areDefaultExercisesHandled(): Boolean = dataStore.data.first()[Keys.DEFAULT_EXERCISES_HANDLED] == true

    suspend fun setDefaultExercisesHandled() {
        dataStore.edit { it[Keys.DEFAULT_EXERCISES_HANDLED] = true }
    }

    private fun Preferences.toSettings(): AppSettings {
        val defaults = AppSettings()
        return AppSettings(
            weightStepG = this[Keys.WEIGHT_STEP_G] ?: defaults.weightStepG,
            defaultSets = this[Keys.DEFAULT_SETS] ?: defaults.defaultSets,
            defaultReps = this[Keys.DEFAULT_REPS] ?: defaults.defaultReps,
            restBetweenSetsSec = this[Keys.REST_BETWEEN_SETS_SEC] ?: defaults.restBetweenSetsSec,
            restBetweenExercisesSec = this[Keys.REST_BETWEEN_EXERCISES_SEC] ?: defaults.restBetweenExercisesSec,
            restBetweenExercisesEnabled = this[Keys.REST_BETWEEN_EXERCISES_ENABLED] ?: defaults.restBetweenExercisesEnabled,
            restEndVibration = this[Keys.REST_END_VIBRATION] ?: defaults.restEndVibration,
            planUpdateMode = this[Keys.PLAN_UPDATE_MODE]
                ?.let { name -> PlanUpdateMode.entries.firstOrNull { it.name == name } }
                ?: defaults.planUpdateMode,
            askWeightIncrease = this[Keys.ASK_WEIGHT_INCREASE] ?: defaults.askWeightIncrease,
            keepScreenOn = this[Keys.KEEP_SCREEN_ON] ?: defaults.keepScreenOn,
            heartRateEnabled = this[Keys.HEART_RATE_ENABLED] ?: defaults.heartRateEnabled,
            body = BodyData(
                weightG = this[Keys.BODY_WEIGHT_G],
                heightCm = this[Keys.BODY_HEIGHT_CM],
                birthYear = this[Keys.BODY_BIRTH_YEAR],
                sex = this[Keys.BODY_SEX]?.let { name -> Sex.entries.firstOrNull { it.name == name } },
            ),
        )
    }

    private fun MutablePreferences.write(settings: AppSettings) {
        this[Keys.WEIGHT_STEP_G] = settings.weightStepG
        this[Keys.DEFAULT_SETS] = settings.defaultSets
        this[Keys.DEFAULT_REPS] = settings.defaultReps
        this[Keys.REST_BETWEEN_SETS_SEC] = settings.restBetweenSetsSec
        this[Keys.REST_BETWEEN_EXERCISES_SEC] = settings.restBetweenExercisesSec
        this[Keys.REST_BETWEEN_EXERCISES_ENABLED] = settings.restBetweenExercisesEnabled
        this[Keys.REST_END_VIBRATION] = settings.restEndVibration
        this[Keys.PLAN_UPDATE_MODE] = settings.planUpdateMode.name
        this[Keys.ASK_WEIGHT_INCREASE] = settings.askWeightIncrease
        this[Keys.KEEP_SCREEN_ON] = settings.keepScreenOn
        this[Keys.HEART_RATE_ENABLED] = settings.heartRateEnabled
        putOrRemove(Keys.BODY_WEIGHT_G, settings.body.weightG)
        putOrRemove(Keys.BODY_HEIGHT_CM, settings.body.heightCm)
        putOrRemove(Keys.BODY_BIRTH_YEAR, settings.body.birthYear)
        putOrRemove(Keys.BODY_SEX, settings.body.sex?.name)
    }

    private fun <T : Any> MutablePreferences.putOrRemove(key: Preferences.Key<T>, value: T?) {
        if (value == null) remove(key) else this[key] = value
    }

    private object Keys {
        val WEIGHT_STEP_G = intPreferencesKey("weightStepDefaultG")
        val DEFAULT_SETS = intPreferencesKey("defaultSets")
        val DEFAULT_REPS = intPreferencesKey("defaultReps")
        val REST_BETWEEN_SETS_SEC = intPreferencesKey("restBetweenSetsSec")
        val REST_BETWEEN_EXERCISES_SEC = intPreferencesKey("restBetweenExercisesSec")
        val REST_BETWEEN_EXERCISES_ENABLED = booleanPreferencesKey("restBetweenExercisesEnabled")
        val REST_END_VIBRATION = booleanPreferencesKey("restEndVibration")
        val PLAN_UPDATE_MODE = stringPreferencesKey("planUpdateMode")
        val ASK_WEIGHT_INCREASE = booleanPreferencesKey("askWeightIncrease")
        val DEFAULT_EXERCISES_HANDLED = booleanPreferencesKey("defaultExercisesHandled")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keepScreenOn")
        val HEART_RATE_ENABLED = booleanPreferencesKey("heartRateEnabled")
        val BODY_WEIGHT_G = intPreferencesKey("bodyWeightG")
        val BODY_HEIGHT_CM = intPreferencesKey("bodyHeightCm")
        val BODY_BIRTH_YEAR = intPreferencesKey("bodyBirthYear")
        val BODY_SEX = stringPreferencesKey("bodySex")
    }
}
