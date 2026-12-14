package com.tfassbender.gymbuddy.ui.settings

import android.content.ContentResolver
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.tfassbender.gymbuddy.data.backup.BackupRepository
import com.tfassbender.gymbuddy.data.backup.RestoreError
import com.tfassbender.gymbuddy.data.backup.RestoreException
import com.tfassbender.gymbuddy.data.repo.WorkoutRepository
import com.tfassbender.gymbuddy.data.settings.SettingsRepository
import com.tfassbender.gymbuddy.domain.AppSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Result of a backup or restore, shown below the buttons. */
enum class BackupMessage { BACKUP_DONE, BACKUP_FAILED, RESTORE_DONE, RESTORE_UNREADABLE, RESTORE_NEWER_VERSION, RESTORE_WORKOUT_RUNNING }

class SettingsViewModel(
    private val repository: SettingsRepository,
    private val backups: BackupRepository,
    private val workouts: WorkoutRepository,
    private val contentResolver: ContentResolver,
) : ViewModel() {

    val settings: StateFlow<AppSettings?> =
        repository.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _message = MutableStateFlow<BackupMessage?>(null)
    val message: StateFlow<BackupMessage?> = _message.asStateFlow()

    fun update(change: (AppSettings) -> AppSettings) {
        viewModelScope.launch { repository.update(change) }
    }

    /** Writes the backup to the file the user created with the system file picker. */
    fun backUp(target: Uri) {
        viewModelScope.launch {
            _message.value = try {
                val json = backups.export()
                withContext(Dispatchers.IO) {
                    contentResolver.openOutputStream(target, "wt")?.use { it.write(json.encodeToByteArray()) } ?: error("No output stream")
                }
                BackupMessage.BACKUP_DONE
            } catch (e: Exception) {
                BackupMessage.BACKUP_FAILED
            }
        }
    }

    /** Replaces all data with the backup in the picked file (the screen asks for confirmation first). */
    fun restore(source: Uri) {
        viewModelScope.launch {
            _message.value = try {
                val json = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(source)?.use { it.readBytes().decodeToString() }
                } ?: throw RestoreException(RestoreError.UNREADABLE)
                backups.restore(json, workoutRunning = workouts.running.first() != null)
                BackupMessage.RESTORE_DONE
            } catch (e: RestoreException) {
                when (e.error) {
                    RestoreError.UNREADABLE -> BackupMessage.RESTORE_UNREADABLE
                    RestoreError.NEWER_VERSION -> BackupMessage.RESTORE_NEWER_VERSION
                    RestoreError.WORKOUT_RUNNING -> BackupMessage.RESTORE_WORKOUT_RUNNING
                }
            } catch (e: Exception) {
                BackupMessage.RESTORE_UNREADABLE
            }
        }
    }
}
