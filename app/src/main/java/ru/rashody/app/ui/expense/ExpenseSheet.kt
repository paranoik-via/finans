package ru.rashody.app.ui.expense

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.Person
import ru.rashody.app.ui.components.CalculatorDialog
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.MoneyFormat

/** Кнопки клавиатуры для полей. */
private val AmountKeyboardOptions =
    KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next)

/**
 * Нижний лист добавления и редактирования расхода:
 * сумма, категория, дата, человек (если создан хоть один) и заметка.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExpenseSheet(
    state: ExpenseSheetState.Open,
    categories: List<Category>,
    persons: List<Person>,
    onSave: (amountKopecks: Long, categoryId: Long, dateMillis: Long, note: String?, personId: Long?) -> Unit,
    onDelete: (Expense) -> Unit,
    onDismiss: () -> Unit
) {
    val editing = state.editing
    val editingKey = editing?.expense?.id

    var amountText by remember(editingKey) {
        mutableStateOf(editing?.let { MoneyFormat.formatPlain(it.expense.amount) } ?: "")
    }
    var selectedCategory by remember(editingKey) {
        mutableStateOf(editing?.category)
    }
    var dateMillis by remember(editingKey) {
        mutableLongStateOf(editing?.expense?.date ?: DateUtils.todayMillis())
    }
    var note by remember(editingKey) {
        mutableStateOf(editing?.expense?.note ?: "")
    }
    var selectedPersonId by remember(editingKey) {
        mutableLongStateOf(editing?.expense?.personId ?: 0L)
    }
    var showDatePicker by remember { mutableStateOf(false) }
    var showCalculator by remember { mutableStateOf(false) }

    val parsedAmount = MoneyFormat.parseToKopecks(amountText)
    val canSave = parsedAmount != null && selectedCategory != null
    val sheetState = androidx.compose.material3.rememberModalBottomSheetState(
        skipPartiallyExpanded = true
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 16.dp, end = 16.dp, bottom = 24.dp)
        ) {
            Text(
                text = if (editing == null) "Новый расход" else "Редактировать расход",
                style = androidx.compose.material3.MaterialTheme.typography.titleLarge
            )
            OutlinedTextField(
                value = amountText,
                onValueChange = { amountText = it },
                label = { Text("Сумма, ₽") },
                keyboardOptions = AmountKeyboardOptions,
                singleLine = true,
                trailingIcon = {
                    TextButton(
                        onClick = { showCalculator = true },
                        contentPadding = PaddingValues(horizontal = 8.dp)
                    ) {
                        Text("🧮", fontSize = 18.sp)
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )
            if (showCalculator) {
                CalculatorDialog(
                    initialExpression = amountText,
                    onResult = { kopecks ->
                        amountText = MoneyFormat.formatPlain(kopecks)
                        showCalculator = false
                    },
                    onDismiss = { showCalculator = false }
                )
            }

            Text(
                text = "Категория",
                style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                categories.forEach { category ->
                    FilterChip(
                        selected = selectedCategory?.id == category.id,
                        onClick = { selectedCategory = category },
                        label = { Text("${category.emoji} ${category.name}") }
                    )
                }
            }

            // «Кто тратит» — необязательная отметка; раздел появляется,
            // только когда создан хотя бы один человек.
            if (persons.isNotEmpty()) {
                Text(
                    text = "Кто (необязательно)",
                    style = androidx.compose.material3.MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    persons.forEach { person ->
                        FilterChip(
                            selected = selectedPersonId == person.id,
                            onClick = {
                                // Повторный тап по выбранному чипу снимает отметку.
                                selectedPersonId =
                                    if (selectedPersonId == person.id) 0L else person.id
                            },
                            label = { Text("${person.emoji} ${person.name}") }
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier.padding(top = 16.dp)
            ) {
                Text(DateUtils.formatDayHeader(DateUtils.toLocalDate(dateMillis)))
            }
            if (showDatePicker) {
                val datePickerState = rememberDatePickerState(
                    initialSelectedDateMillis = DateUtils.toDatePickerMillis(dateMillis)
                )
                DatePickerDialog(
                    onDismissRequest = { showDatePicker = false },
                    confirmButton = {
                        TextButton(
                            onClick = {
                                datePickerState.selectedDateMillis?.let { utc ->
                                    dateMillis = DateUtils.fromDatePickerMillis(utc)
                                }
                                showDatePicker = false
                            }
                        ) { Text("ОК") }
                    },
                    dismissButton = {
                        TextButton(onClick = { showDatePicker = false }) { Text("Отмена") }
                    }
                ) {
                    DatePicker(state = datePickerState)
                }
            }

            OutlinedTextField(
                value = note,
                onValueChange = { note = it },
                label = { Text("Заметка (необязательно)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Button(
                    onClick = {
                        val amount = parsedAmount
                        val category = selectedCategory
                        if (amount != null && category != null) {
                            onSave(
                                amount,
                                category.id,
                                dateMillis,
                                note.trim().ifEmpty { null },
                                selectedPersonId.takeIf { it != 0L }
                            )
                        }
                    },
                    enabled = canSave
                ) {
                    Text("Сохранить")
                }
                if (editing != null) {
                    Spacer(Modifier.width(4.dp))
                    TextButton(onClick = { onDelete(editing.expense) }) {
                        Text(
                            text = "Удалить",
                            color = androidx.compose.material3.MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}
