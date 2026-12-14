package ru.rashody.app.ui.expense

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import ru.rashody.app.AppContainer
import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.Person
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Состояние нижнего листа добавления/редактирования расхода. */
sealed interface ExpenseSheetState {
    data object Closed : ExpenseSheetState
    data class Open(val editing: ExpenseWithCategory?) : ExpenseSheetState
}

/**
 * Общее для экранов, где расход открывается в листе [ExpenseSheet]
 * («Расходы», «Отчёт»): категории и люди для чипов, состояние листа,
 * сохранение и удаление.
 */
abstract class ExpenseEditingViewModel(private val container: AppContainer) : ViewModel() {

    val categories: StateFlow<List<Category>> =
        container.categoryRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val persons: StateFlow<List<Person>> =
        container.personRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _sheetState = MutableStateFlow<ExpenseSheetState>(ExpenseSheetState.Closed)
    val sheetState: StateFlow<ExpenseSheetState> = _sheetState.asStateFlow()

    fun openAddSheet() {
        _sheetState.value = ExpenseSheetState.Open(null)
    }

    fun openEditSheet(item: ExpenseWithCategory) {
        _sheetState.value = ExpenseSheetState.Open(item)
    }

    fun closeSheet() {
        _sheetState.value = ExpenseSheetState.Closed
    }

    fun saveExpense(
        amountKopecks: Long,
        categoryId: Long,
        dateMillis: Long,
        note: String?,
        personId: Long?
    ) {
        viewModelScope.launch {
            val editing = (_sheetState.value as? ExpenseSheetState.Open)
                ?.editing?.expense
            if (editing == null) {
                container.expenseRepository.add(
                    amountKopecks, categoryId, dateMillis, note, personId
                )
            } else {
                container.expenseRepository.update(
                    editing.copy(
                        amount = amountKopecks,
                        categoryId = categoryId,
                        date = dateMillis,
                        note = note,
                        personId = personId
                    )
                )
            }
            closeSheet()
        }
    }

    fun deleteExpense(expense: Expense) {
        viewModelScope.launch {
            container.expenseRepository.delete(expense)
            closeSheet()
        }
    }
}
