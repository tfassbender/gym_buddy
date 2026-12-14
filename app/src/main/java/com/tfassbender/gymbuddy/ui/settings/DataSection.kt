package com.tfassbender.gymbuddy.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.tfassbender.gymbuddy.R
import com.tfassbender.gymbuddy.ui.common.ConfirmDialog
import com.tfassbender.gymbuddy.ui.common.SectionHeader
import java.time.LocalDate

/** "Data": back up all data to a JSON file, or restore it (mockup phone-07). Uses the system file picker. */
@Composable
internal fun DataSection(viewModel: SettingsViewModel) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    var restoreSource by remember { mutableStateOf<Uri?>(null) }
    val createFile = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        uri?.let(viewModel::backUp)
    }
    val openFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> restoreSource = uri }

    SectionHeader(stringResource(R.string.settings_data))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        OutlinedButton(onClick = { createFile.launch("gym-buddy-backup-${LocalDate.now()}.json") }, modifier = Modifier.weight(1f).height(52.dp)) {
            Text(stringResource(R.string.backup))
        }
        OutlinedButton(onClick = { openFile.launch(arrayOf("application/json", "*/*")) }, modifier = Modifier.weight(1f).height(52.dp)) {
            Text(stringResource(R.string.restore))
        }
    }
    message?.let {
        Text(stringResource(it.text()), modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.primary)
    }
    restoreSource?.let { uri ->
        ConfirmDialog(
            title = stringResource(R.string.restore),
            message = stringResource(R.string.restore_confirm),
            confirmText = stringResource(R.string.restore),
            onConfirm = { restoreSource = null; viewModel.restore(uri) },
            onDismiss = { restoreSource = null },
        )
    }
}

private fun BackupMessage.text(): Int = when (this) {
    BackupMessage.BACKUP_DONE -> R.string.backup_done
    BackupMessage.BACKUP_FAILED -> R.string.backup_failed
    BackupMessage.RESTORE_DONE -> R.string.restore_done
    BackupMessage.RESTORE_UNREADABLE -> R.string.restore_unreadable
    BackupMessage.RESTORE_NEWER_VERSION -> R.string.restore_newer_version
    BackupMessage.RESTORE_WORKOUT_RUNNING -> R.string.restore_workout_running
}
