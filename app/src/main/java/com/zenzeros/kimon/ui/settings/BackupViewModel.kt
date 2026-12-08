package com.zenzeros.kimon.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.zenzeros.kimon.data.backup.BackupRepository
import com.zenzeros.kimon.data.backup.RestoreSummary
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    fun exportBackup(uri: Uri) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = backupRepository.exportBackupToUri(uri)
                _events.send(if (result.isSuccess) BackupUiEvent.ExportSuccess else BackupUiEvent.ExportError)
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun importBackup(uri: Uri, replaceExisting: Boolean) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = backupRepository.importBackupFromUri(uri = uri, replaceExisting = replaceExisting)
                if (result.isSuccess) {
                    _events.send(BackupUiEvent.RestoreSuccess(result.getOrNull()))
                } else {
                    _events.send(BackupUiEvent.RestoreError)
                }
            } finally {
                _isBusy.value = false
            }
        }
    }

    fun clearAllData() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val result = backupRepository.clearAllData()
                _events.send(if (result.isSuccess) BackupUiEvent.ClearSuccess else BackupUiEvent.ClearError)
            } finally {
                _isBusy.value = false
            }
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
