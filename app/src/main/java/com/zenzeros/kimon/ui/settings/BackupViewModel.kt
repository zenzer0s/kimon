package com.zenzeros.kimon.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.data.backup.BackupRepository
import com.zenzeros.kimon.data.backup.RestoreSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch

sealed interface BackupUiEvent {
    data object ExportSuccess : BackupUiEvent
    data object ExportError : BackupUiEvent
    data class RestoreSuccess(val summary: RestoreSummary?) : BackupUiEvent
    data object RestoreError : BackupUiEvent
    data object ClearSuccess : BackupUiEvent
    data object ClearError : BackupUiEvent
}

class BackupViewModel(
    private val backupRepository: BackupRepository
) : ViewModel() {

    private val _events = Channel<BackupUiEvent>(Channel.BUFFERED)
    val events: Flow<BackupUiEvent> = _events.receiveAsFlow()

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            val result = backupRepository.exportBackupToUri(uri)
            _events.send(if (result.isSuccess) BackupUiEvent.ExportSuccess else BackupUiEvent.ExportError)
        }
    }

    fun importBackup(uri: Uri, replaceExisting: Boolean) {
        viewModelScope.launch {
            val result = backupRepository.importBackupFromUri(uri = uri, replaceExisting = replaceExisting)
            if (result.isSuccess) {
                _events.send(BackupUiEvent.RestoreSuccess(result.getOrNull()))
            } else {
                _events.send(BackupUiEvent.RestoreError)
            }
        }
    }

    fun clearAllData() {
        viewModelScope.launch {
            val result = backupRepository.clearAllData()
            _events.send(if (result.isSuccess) BackupUiEvent.ClearSuccess else BackupUiEvent.ClearError)
        }
    }

    class Factory(
        private val backupRepository: BackupRepository
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return BackupViewModel(backupRepository) as T
        }
    }
}
