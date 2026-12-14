package ru.rashody.app.ui.home

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import ru.rashody.app.ui.components.MonthHeader
import ru.rashody.app.ui.expense.ExpenseSheet
import ru.rashody.app.ui.expense.ExpenseSheetState

private val BUTTON_SIZE = 160.dp

/** Главный экран: сумма за месяц и большая круглая кнопка «+» по центру. */
@Composable
fun HomeScreen(
    onMenu: () -> Unit,
    onOpenSettings: () -> Unit,
    viewModel: HomeViewModel = viewModel(factory = HomeViewModel.Factory)
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val sheetState by viewModel.sheetState.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val persons by viewModel.persons.collectAsStateWithLifecycle()
    val budget by viewModel.monthlyBudget.collectAsStateWithLifecycle()
    val reminder by viewModel.backupReminder.collectAsStateWithLifecycle()

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            IconButton(onClick = onMenu) {
                Icon(Icons.Filled.Menu, contentDescription = "Меню")
            }
            MonthHeader(
                monthSpent = uiState.monthSpent,
                budgetKopecks = budget,
                modifier = Modifier.padding(start = 16.dp, end = 16.dp)
            )
            reminder?.let { reminderData ->
                BackupReminderBanner(
                    neverBackedUp = reminderData.neverBackedUp,
                    onOpenSettings = onOpenSettings,
                    onSnooze = viewModel::snoozeBackupReminder,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp)
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                FloatingActionButton(
                    onClick = viewModel::openAddSheet,
                    shape = CircleShape,
                    modifier = Modifier.size(BUTTON_SIZE)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Добавить расход",
                        modifier = Modifier.size(72.dp)
                    )
                }
            }
        }
    }

    when (val state = sheetState) {
        is ExpenseSheetState.Open -> ExpenseSheet(
            state = state,
            categories = categories,
            persons = persons,
            onSave = viewModel::saveExpense,
            onDelete = viewModel::deleteExpense,
            onDismiss = viewModel::closeSheet
        )
        ExpenseSheetState.Closed -> Unit
    }
}

/** Баннер «пора сделать копию данных» под карточкой месяца. */
@Composable
private fun BackupReminderBanner(
    neverBackedUp: Boolean,
    onOpenSettings: () -> Unit,
    onSnooze: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            Modifier.padding(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 4.dp
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Outlined.Warning,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                )
                Spacer(Modifier.size(12.dp))
                Text(
                    text = if (neverBackedUp) {
                        "Резервная копия ещё не создавалась. Включите автобэкап — " +
                            "и раз в неделю данные будут сохраняться сами."
                    } else {
                        "Вы не делали резервную копию больше месяца. " +
                            "Проверьте автобэкап в настройках."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSecondaryContainer
                )
            }
            Row {
                TextButton(onClick = onOpenSettings) { Text("Настроить") }
                TextButton(onClick = onSnooze) { Text("Позже") }
            }
        }
    }
}
