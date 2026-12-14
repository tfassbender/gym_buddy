package com.tfassbender.gymbuddy.ui.exercises

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.data.repo.ExerciseRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.Exercise
import com.tfassbender.gymbuddy.domain.ExerciseSetting
import com.tfassbender.gymbuddy.domain.ExerciseType
import com.tfassbender.gymbuddy.domain.IdGenerator
import com.tfassbender.gymbuddy.domain.catalog.ExerciseCatalog
import com.tfassbender.gymbuddy.domain.catalog.PredefinedExercise
import com.tfassbender.gymbuddy.domain.displayName
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The editable fields of an exercise. [nameKey] is set while the name is an unchanged catalog name. */
data class ExerciseForm(
    val id: String,
    val name: String = "",
    val nameKey: String? = null,
    val type: ExerciseType = ExerciseType.STRENGTH,
    val weightStepG: Int,
    val settings: List<ExerciseSetting> = emptyList(),
    val info: String = "",
    val isNew: Boolean,
) {
    val canSave: Boolean get() = name.isNotBlank()
}

/** Edits an existing exercise, or creates a new one when [exerciseId] is null (mockup phone-03). */
class ExerciseEditViewModel(
    private val exerciseId: String?,
    private val language: String,
    private val exercises: ExerciseRepository,
    private val settingsRepository: SettingsRepository,
    private val ids: IdGenerator,
) : ViewModel() {

    private val _form = MutableStateFlow<ExerciseForm?>(null)
    val form: StateFlow<ExerciseForm?> = _form.asStateFlow()

    private val _done = MutableStateFlow(false)
    /** True once the exercise was saved or archived; the screen then navigates back. */
    val done: StateFlow<Boolean> = _done.asStateFlow()

    private var original: Exercise? = null

    init {
        viewModelScope.launch {
            val existing = exerciseId?.let { exercises.get(it) }
            original = existing
            _form.value = existing?.toForm() ?: ExerciseForm(
                id = ids.newId(),
                weightStepG = settingsRepository.current().weightStepG,
                isNew = true,
            )
        }
    }

    /** Catalog entries whose name contains the typed text (in the current language). */
    fun suggestions(query: String): List<PredefinedExercise> {
        if (query.isBlank()) return ExerciseCatalog.all
        return ExerciseCatalog.all.filter { it.name.get(language).contains(query.trim(), ignoreCase = true) }
    }

    fun onNameChange(name: String) = edit {
        // Typing turns a catalog exercise into a free-text one, unless the text is the catalog name again.
        val key = it.nameKey?.takeIf { key -> ExerciseCatalog.find(key)?.name?.get(language) == name }
        it.copy(name = name, nameKey = key)
    }

    fun onCatalogPick(entry: PredefinedExercise) = edit {
        it.copy(
            name = entry.name.get(language),
            nameKey = entry.key,
            type = entry.type,
            // Only prefill settings if the user has not entered any yet.
            settings = it.settings.ifEmpty { entry.settingKeys.map { key -> ExerciseSetting(key.get(language), "") } },
        )
    }

    fun onTypeChange(type: ExerciseType) = edit { it.copy(type = type) }
    fun onWeightStepChange(deltaG: Int) = edit { it.copy(weightStepG = (it.weightStepG + deltaG).coerceIn(250, 20_000)) }
    fun onInfoChange(info: String) = edit { it.copy(info = info) }
    fun onAddSetting() = edit { it.copy(settings = it.settings + ExerciseSetting("", "")) }
    fun onRemoveSetting(index: Int) = edit { it.copy(settings = it.settings.filterIndexed { i, _ -> i != index }) }
    fun onSettingChange(index: Int, setting: ExerciseSetting) =
        edit { it.copy(settings = it.settings.mapIndexed { i, s -> if (i == index) setting else s }) }

    fun save() {
        val form = _form.value ?: return
        if (!form.canSave) return
        viewModelScope.launch {
            exercises.save(form.toExercise())
            _done.value = true
        }
    }

    fun archive() {
        val id = original?.id ?: return
        viewModelScope.launch {
            exercises.archive(id)
            _done.value = true
        }
    }

    private fun edit(change: (ExerciseForm) -> ExerciseForm) = _form.update { it?.let(change) }

    private fun Exercise.toForm() = ExerciseForm(
        id = id, name = displayName(language), nameKey = nameKey, type = type, weightStepG = weightStepG,
        settings = defaultSettings, info = info.orEmpty(), isNew = false,
    )

    private fun ExerciseForm.toExercise(): Exercise {
        val base = original ?: Exercise(id = id, customName = name.trim(), type = type)
        return base.copy(
            nameKey = nameKey,
            customName = if (nameKey == null) name.trim() else null,
            type = type,
            weightStepG = weightStepG,
            defaultSettings = settings,
            info = info.trim().ifEmpty { null },
        )
    }
}
