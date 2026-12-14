package ru.rashody.app.data.repo

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import ru.rashody.app.data.export.JsonExporter
import ru.rashody.app.util.BackupPolicy
import java.time.LocalDate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.backupDataStore: DataStore<Preferences> by preferencesDataStore(name = "backup")

/**
 * Автобэкап: раз в неделю сам сохраняет JSON-копию всех данных
 * в SAF-папку, выбранную один раз в настройках. Здесь же — когда
 * делалась последняя копия (ручной экспорт тоже считается) и когда
 * пользователь в последний раз откладывал напоминание.
 */
class BackupRepository(
    private val context: Context,
    private val jsonExporter: JsonExporter
) {

    private val dirKey = stringPreferencesKey("backup_dir_uri")
    private val lastAtKey = longPreferencesKey("last_backup_at")
    private val snoozeKey = longPreferencesKey("reminder_snooze_until")

    /** Дерево-Uri выбранной папки; null — автобэкап выключен. */
    val backupDir: Flow<String?> =
        context.backupDataStore.data.map { prefs -> prefs[dirKey] }

    /** Момент последней копии (эпоха, мс); 0 — копий не было. */
    val lastBackupAt: Flow<Long> =
        context.backupDataStore.data.map { prefs -> prefs[lastAtKey] ?: 0L }

    /** До какого момента пользователь просил не напоминать о копии. */
    val reminderSnoozeUntil: Flow<Long> =
        context.backupDataStore.data.map { prefs -> prefs[snoozeKey] ?: 0L }

    suspend fun getBackupDir(): String? =
        context.backupDataStore.data.first()[dirKey]

    suspend fun getLastBackupAt(): Long =
        context.backupDataStore.data.first()[lastAtKey] ?: 0L

    /** Запоминает папку, выбранную в системном диалоге, и включает автобэкап. */
    suspend fun setBackupDir(treeUri: Uri) {
        try {
            context.contentResolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        } catch (e: SecurityException) {
            // Провайдер не даёт доступ насовсем — работаем, пока действует
            // текущее разрешение; при следующем запуске копия может не пройти.
        }
        context.backupDataStore.edit { prefs -> prefs[dirKey] = treeUri.toString() }
    }

    suspend fun clearBackupDir() {
        context.backupDataStore.edit { prefs -> prefs.remove(dirKey) }
    }

    /** Отмечает, что копия только что была сделана (в том числе вручную). */
    suspend fun markBackupDone() {
        context.backupDataStore.edit { prefs ->
            prefs[lastAtKey] = System.currentTimeMillis()
        }
    }

    /** «Позже» на напоминании: спрятать его на месяц. */
    suspend fun snoozeReminder() {
        context.backupDataStore.edit { prefs ->
            prefs[snoozeKey] = System.currentTimeMillis() + BackupPolicy.REMINDER_INTERVAL_MS
        }
    }

    /** Сохраняет JSON-копию в выбранную папку; возвращает имя созданного файла. */
    suspend fun backupNow(): String {
        val treeUri = Uri.parse(getBackupDir() ?: error("Папка для автобэкапа не выбрана"))
        val rootDoc = DocumentsContract.buildDocumentUriUsingTree(
            treeUri,
            DocumentsContract.getTreeDocumentId(treeUri)
        )
        val name = "finans_backup_${LocalDate.now()}.json"
        val fileUri = DocumentsContract.createDocument(
            context.contentResolver,
            rootDoc,
            "application/json",
            name
        ) ?: error("Не удалось создать файл в папке автобэкапа")
        jsonExporter.export(fileUri)
        markBackupDone()
        return name
    }

    /**
     * Сохраняет копию, если с прошлой прошло больше недели. Вызывается при
     * запуске приложения: данные меняются только пока оно открыто, так что
     * проверки на старте достаточно.
     */
    suspend fun maybeAutoBackup() {
        if (getBackupDir() == null) return
        if (!BackupPolicy.isAutoDue(getLastBackupAt(), System.currentTimeMillis())) return
        try {
            backupNow()
        } catch (e: Exception) {
            // Папка недоступна (перемещена, разрешение слетело) — попробуем при следующем запуске.
        }
    }
}
