package ru.rashody.app.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.rashody.app.data.export.ImportMode
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.MoneyFormat
import java.time.LocalDate

/** Настройки: категории, люди, экспорт и импорт данных. */
@Composable
fun SettingsScreen(
    onMenu: () -> Unit,
    onOpenCategories: () -> Unit,
    onOpenPersons: () -> Unit,
    viewModel: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory)
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val importing by viewModel.importing.collectAsStateWithLifecycle()
    val importResult by viewModel.importResult.collectAsStateWithLifecycle()
    val jsonResult by viewModel.jsonResult.collectAsStateWithLifecycle()
    val jsonPending by viewModel.jsonPending.collectAsStateWithLifecycle()
    val budget by viewModel.monthlyBudget.collectAsStateWithLifecycle()
    val backupDir by viewModel.backupDir.collectAsStateWithLifecycle()
    val lastBackupAt by viewModel.lastBackupAt.collectAsStateWithLifecycle()
    var showBudgetDialog by remember { mutableStateOf(false) }

    LaunchedEffect(viewModel) {
        viewModel.message.collect { message ->
            if (message != null) {
                snackbarHostState.showSnackbar(message)
                viewModel.onMessageShown()
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> viewModel.exportTo(uri) }

    val excelExportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument(XLSX_MIME)
    ) { uri -> viewModel.exportExcelTo(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> viewModel.importFrom(uri) }

    val jsonImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> viewModel.onJsonFileChosen(uri) }

    val dirPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri -> viewModel.chooseBackupDir(uri) }

    Scaffold(snackbarHost = { SnackbarHost(snackbarHostState) }) { padding ->
        // Строк стало много (бюджет, автобэкап): без прокрутки низ уходит за экран.
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
        ) {
            IconButton(onClick = onMenu) {
                Icon(Icons.Filled.Menu, contentDescription = "Меню")
            }
            Text(
                text = "Настройки",
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp)
            )
            SettingRow(
                title = "Категории",
                subtitle = "Создание, изменение и удаление категорий расходов",
                onClick = onOpenCategories
            )
            HorizontalDivider()
            SettingRow(
                title = "Люди",
                subtitle = "«Кто тратит»: отметка в расходах и разбивка отчёта по людям",
                onClick = onOpenPersons
            )
            HorizontalDivider()
            SettingRow(
                title = "Месячный бюджет",
                subtitle = if (budget > 0) {
                    "Лимит: ${MoneyFormat.formatRub(budget)} — на карточке месяца полоса «потрачено из лимита»"
                } else {
                    "Не задан — задайте лимит, чтобы видеть полосу расходов на карточке месяца"
                },
                onClick = { showBudgetDialog = true }
            )
            HorizontalDivider()
            SettingRow(
                title = "Экспорт данных",
                subtitle = "Сохранить все данные (расходы, категории, люди, баланс) в JSON-файл",
                onClick = {
                    exportLauncher.launch("finans_backup_${LocalDate.now()}.json")
                }
            )
            HorizontalDivider()
            SettingRow(
                title = "Экспорт в Excel",
                subtitle = "Сохранить расходы в таблицу .xlsx — такой файл можно импортировать обратно",
                onClick = {
                    excelExportLauncher.launch("finans_${LocalDate.now()}.xlsx")
                }
            )
            HorizontalDivider()
            SettingRow(
                title = "Импорт из Excel",
                subtitle = "Загрузить расходы из файла .xls или .xlsx (столбцы «Дата», «Сумма», «Категория», «Заметка», «Кто»)",
                onClick = {
                    importLauncher.launch(
                        arrayOf(
                            XLSX_MIME,
                            "application/vnd.ms-excel",
                            "application/octet-stream"
                        )
                    )
                }
            )
            HorizontalDivider()
            SettingRow(
                title = "Импорт из JSON",
                subtitle = "Загрузить данные из файла «Экспорта данных»: объединить с текущими или заменить их",
                onClick = {
                    jsonImportLauncher.launch(
                        arrayOf(
                            "application/json",
                            "application/octet-stream",
                            "text/plain"
                        )
                    )
                }
            )
            if (importing) {
                LinearProgressIndicator(Modifier.fillMaxWidth())
            }
            HorizontalDivider()
            SettingRow(
                title = "Автобэкап",
                subtitle = when {
                    backupDir != null && lastBackupAt > 0 ->
                        "Включён · раз в неделю копия сама сохраняется в выбранную папку\n" +
                            "Последняя копия: " +
                            DateUtils.formatDayHeader(DateUtils.toLocalDate(lastBackupAt))
                    backupDir != null ->
                        "Включён · раз в неделю копия сама сохранится в выбранную папку\n" +
                            "Копий пока не было"
                    else ->
                        "Выключен · выберите папку — и раз в неделю копия данных будет сохраняться сама"
                },
                onClick = { dirPicker.launch(null) }
            )
            if (backupDir != null) {
                HorizontalDivider()
                SettingRow(
                    title = "Сделать копию сейчас",
                    subtitle = "Сохранить JSON-копию в папку автобэкапа немедленно",
                    onClick = viewModel::backupNow
                )
                HorizontalDivider()
                SettingRow(
                    title = "Отключить автобэкап",
                    subtitle = "Копии перестанут делаться сами; «Экспорт данных» останется",
                    onClick = viewModel::disableAutoBackup
                )
            }
            HorizontalDivider()
            SettingRow(
                title = "О приложении",
                subtitle = "Учёт расходов, версия 1.0.1"
            )
            HorizontalDivider()
            val context = LocalContext.current
            SettingRow(
                title = "Политика конфиденциальности",
                subtitle = "Приложение не собирает данные — подробности открываются в браузере",
                onClick = {
                    context.startActivity(
                        android.content.Intent(
                            android.content.Intent.ACTION_VIEW,
                            android.net.Uri.parse(PRIVACY_URL)
                        )
                    )
                }
            )
        }
    }

    importResult?.let { result ->
        AlertDialog(
            onDismissRequest = viewModel::onImportResultShown,
            title = { Text("Импорт завершён") },
            text = {
                Column {
                    Text(
                        text = "Добавлено расходов: ${result.imported}\n" +
                            "Пропущено повторов: ${result.duplicates}\n" +
                            "Строк с ошибками: ${result.invalid}\n" +
                            "Всего строк в файле: ${result.total}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (result.imported == 0) {
                        Text(
                            text = "Ничего не добавлено: проверьте, что в файле есть даты и суммы, " +
                                "а строки не совпадают с уже имеющимися расходами.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::onImportResultShown) { Text("ОК") }
            }
        )
    }

    if (jsonPending) {
        AlertDialog(
            onDismissRequest = viewModel::cancelJsonImport,
            title = { Text("Импорт из JSON") },
            text = {
                Text(
                    text = "Как загрузить данные из файла?\n\n" +
                        "Объединить — добавить расходы и недостающие категории и людей, " +
                        "одинаковые записи пропустить. Начальный баланс не изменится.\n\n" +
                        "Заменить — удалить текущие расходы, планы, категории и людей " +
                        "и загрузить всё из файла, включая начальный баланс.",
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                TextButton(onClick = { viewModel.importJson(ImportMode.MERGE) }) {
                    Text("Объединить")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { viewModel.importJson(ImportMode.REPLACE) }) {
                        Text(
                            text = "Заменить",
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = viewModel::cancelJsonImport) { Text("Отмена") }
                }
            }
        )
    }

    jsonResult?.let { result ->
        AlertDialog(
            onDismissRequest = viewModel::onJsonResultShown,
            title = { Text("Импорт завершён") },
            text = {
                Column {
                    Text(
                        text = (if (result.mode == ImportMode.REPLACE) "Данные заменены файлом"
                        else "Данные добавлены к текущим") + "\n\n" +
                            "Добавлено расходов: ${result.imported}\n" +
                            "Пропущено повторов: ${result.duplicates}\n" +
                            "Записей с ошибками: ${result.invalid}\n" +
                            "Создано категорий: ${result.categoriesAdded}\n" +
                            "Создано людей: ${result.personsAdded}\n" +
                            "Восстановлено планов: ${result.plansRestored}" +
                            (if (result.plansSkipped > 0) {
                                "\nПропущено планов с ошибками: ${result.plansSkipped}"
                            } else "") +
                            "\nВсего расходов в файле: ${result.total}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    if (result.balanceSet) {
                        Text(
                            text = "Начальный баланс восстановлен из файла.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = viewModel::onJsonResultShown) { Text("ОК") }
            }
        )
    }

    if (showBudgetDialog) {
        BudgetDialog(
            currentKopecks = budget,
            onSave = { kopecks ->
                viewModel.setMonthlyBudget(kopecks)
                showBudgetDialog = false
            },
            onDismiss = { showBudgetDialog = false }
        )
    }
}

/** Диалог лимита месяца: пустое поле снимает лимит. */
@Composable
private fun BudgetDialog(
    currentKopecks: Long,
    onSave: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var text by remember {
        mutableStateOf(if (currentKopecks > 0) MoneyFormat.formatPlain(currentKopecks) else "")
    }
    var isError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Месячный бюджет") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = {
                    text = it
                    isError = false
                },
                label = { Text("Лимит, ₽") },
                isError = isError,
                supportingText = {
                    Text(
                        if (isError) "Некорректная сумма"
                        else "Пустое поле — снять лимит"
                    )
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Done
                ),
                singleLine = true
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (text.isBlank()) {
                        onSave(0L)
                    } else {
                        when (val kopecks = MoneyFormat.parseToKopecks(text, allowZero = true)) {
                            null -> isError = true
                            0L -> onSave(0L)
                            else -> onSave(kopecks)
                        }
                    }
                }
            ) { Text("Сохранить") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Отмена") }
        }
    )
}

private const val XLSX_MIME = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"

/** Страница политики (GitHub Pages); открывается в браузере — само приложение в сеть не ходит. */
private const val PRIVACY_URL = "https://paranoik-via.github.io/"

@Composable
private fun SettingRow(
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 16.dp, vertical = 16.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium
        )
        Spacer(Modifier.padding(top = 2.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
