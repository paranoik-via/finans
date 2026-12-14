package ru.rashody.app.ui.settings

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.rashody.app.AppContainer
import ru.rashody.app.FinansApp
import ru.rashody.app.data.export.ImportMode
import ru.rashody.app.data.export.JsonImportResult
import ru.rashody.app.data.xlsx.ImportResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _importing = MutableStateFlow(false)
    val importing: StateFlow<Boolean> = _importing.asStateFlow()

    private val _importResult = MutableStateFlow<ImportResult?>(null)
    val importResult: StateFlow<ImportResult?> = _importResult.asStateFlow()

    private val _jsonResult = MutableStateFlow<JsonImportResult?>(null)
    val jsonResult: StateFlow<JsonImportResult?> = _jsonResult.asStateFlow()

    /** Выбранный JSON-файл ждёт, пока пользователь выберет режим загрузки. */
    private val _jsonPending = MutableStateFlow(false)
    val jsonPending: StateFlow<Boolean> = _jsonPending.asStateFlow()
    private var pendingJsonUri: Uri? = null

    /** Лимит расходов на месяц, 0 — не задан. */
    val monthlyBudget: StateFlow<Long> =
        container.balanceRepository.monthlyBudget
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    /** Папка автобэкапа (SAF tree uri), null — не выбрана. */
    val backupDir: StateFlow<String?> =
        container.backupRepository.backupDir
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Когда делалась последняя копия (авто или вручную), 0 — никогда. */
    val lastBackupAt: StateFlow<Long> =
        container.backupRepository.lastBackupAt
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    fun setMonthlyBudget(kopecks: Long) {
        viewModelScope.launch { container.balanceRepository.setMonthlyBudget(kopecks) }
    }

    /** Папка выбрана — включаем автобэкап и сразу делаем первую копию. */
    fun chooseBackupDir(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            try {
                container.backupRepository.setBackupDir(uri)
                val name = container.backupRepository.backupNow()
                _message.value = "Автобэкап включён · копия сохранена: $name"
            } catch (e: Exception) {
                _message.value = "Автобэкап включён, но копию сделать не удалось: " +
                    "${e.message ?: "неизвестная ошибка"}"
            }
        }
    }

    fun backupNow() {
        viewModelScope.launch {
            try {
                val name = container.backupRepository.backupNow()
                _message.value = "Копия сохранена: $name"
            } catch (e: Exception) {
                _message.value = "Не удалось сохранить копию: ${e.message ?: "неизвестная ошибка"}"
            }
        }
    }

    fun disableAutoBackup() {
        viewModelScope.launch {
            container.backupRepository.clearBackupDir()
            _message.value = "Автобэкап выключен"
        }
    }

    fun exportTo(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            try {
                container.jsonExporter.export(uri)
                // Ручной экспорт тоже копия данных: обновляет «последнюю копию»
                // и прячет напоминание на главной.
                container.backupRepository.markBackupDone()
                _message.value = "Данные сохранены в файл"
            } catch (e: Exception) {
                _message.value = "Ошибка экспорта: ${e.message ?: "неизвестная"}"
            }
        }
    }

    fun exportExcelTo(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            try {
                container.xlsxExporter.export(uri)
                container.backupRepository.markBackupDone()
                _message.value = "Таблица Excel сохранена"
            } catch (e: Exception) {
                _message.value = "Ошибка экспорта: ${e.message ?: "неизвестная"}"
            }
        }
    }

    fun importFrom(uri: Uri?) {
        if (uri == null) return
        viewModelScope.launch {
            _importing.value = true
            try {
                _importResult.value = container.xlsxImporter.import(uri)
            } catch (e: Exception) {
                _message.value = "Ошибка импорта: ${e.message ?: "неизвестная"}"
            } finally {
                _importing.value = false
            }
        }
    }

    fun onJsonFileChosen(uri: Uri?) {
        if (uri == null) return
        pendingJsonUri = uri
        _jsonPending.value = true
    }

    fun cancelJsonImport() {
        pendingJsonUri = null
        _jsonPending.value = false
    }

    fun importJson(mode: ImportMode) {
        val uri = pendingJsonUri ?: return
        pendingJsonUri = null
        _jsonPending.value = false
        viewModelScope.launch {
            _importing.value = true
            try {
                _jsonResult.value = container.jsonImporter.import(uri, mode)
            } catch (e: Exception) {
                _message.value = "Ошибка импорта: ${e.message ?: "неизвестная"}"
            } finally {
                _importing.value = false
            }
        }
    }

    fun onMessageShown() {
        _message.value = null
    }

    fun onImportResultShown() {
        _importResult.value = null
    }

    fun onJsonResultShown() {
        _jsonResult.value = null
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FinansApp
                SettingsViewModel(app.container)
            }
        }
    }
}
