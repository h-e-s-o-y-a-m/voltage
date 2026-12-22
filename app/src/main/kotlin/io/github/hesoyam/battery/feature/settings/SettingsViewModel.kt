package io.github.hesoyam.battery.feature.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import io.github.hesoyam.battery.BuildConfig
import io.github.hesoyam.battery.R
import io.github.hesoyam.battery.data.export.ExportService
import io.github.hesoyam.battery.data.repository.HistoryRepository
import io.github.hesoyam.battery.data.settings.AppSettings
import io.github.hesoyam.battery.data.settings.SettingsRepository
import io.github.hesoyam.battery.service.SessionRecorderService
import io.github.hesoyam.battery.widget.WidgetUpdater
import io.github.hesoyam.battery.work.SnapshotWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val settingsRepo: SettingsRepository,
    private val history: HistoryRepository,
    private val export: ExportService,
) : ViewModel() {
    val settings: StateFlow<AppSettings?> = settingsRepo.settings.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _messages = Channel<String>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    fun update(transform: (AppSettings) -> AppSettings) = viewModelScope.launch { settingsRepo.update(transform) }

    fun setDetailedRecording(on: Boolean) = viewModelScope.launch {
        settingsRepo.update { it.copy(detailedRecording = on) }
        if (on) {
            if (SessionRecorderService.start(context)) settingsRepo.update { it.copy(recorderStartBlocked = false) }
        } else {
            SessionRecorderService.stop(context)
        }
    }

    fun setSnapshots(on: Boolean) = viewModelScope.launch {
        settingsRepo.update { it.copy(backgroundSnapshots = on) }
        SnapshotWorker.schedule(context, on)
    }

    fun exportSessions(uri: Uri) = write(uri) { export.writeSessionsCsv(it) }
    fun exportSamples(uri: Uri) = write(uri) { export.writeSamplesCsv(it) }
    fun backup(uri: Uri) = write(uri) { export.writeBackup(it, BuildConfig.VERSION_NAME) }

    fun restore(uri: Uri) = viewModelScope.launch {
        val msg = try {
            val result = withContext(NonCancellable + Dispatchers.IO) {
                context.contentResolver.openInputStream(uri)?.use { export.restore(it) } ?: error("no stream")
            }
            WidgetUpdater.updateAll(context)
            context.getString(R.string.set_restore_done, result.sessions)
        } catch (e: Exception) {
            context.getString(R.string.set_restore_failed)
        }
        _messages.send(msg)
    }

    fun deleteAll() = viewModelScope.launch {
        history.deleteAll()
        WidgetUpdater.updateAll(context)
        _messages.send(context.getString(R.string.set_deleted))
    }

    private fun write(uri: Uri, block: suspend (java.io.OutputStream) -> Unit) = viewModelScope.launch {
        val ok = try {
            // Leaving the screen must not cut the file short.
            withContext(NonCancellable + Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { block(it) } ?: error("no stream") }
            true
        } catch (e: Exception) {
            false
        }
        _messages.send(context.getString(if (ok) R.string.set_export_done else R.string.set_export_failed))
    }
}
