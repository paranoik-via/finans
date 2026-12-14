package ru.rashody.app.ui.home

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.rashody.app.AppContainer
import ru.rashody.app.FinansApp
import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.ui.expense.ExpenseEditingViewModel
import ru.rashody.app.util.BackupPolicy
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.DayExpenses
import ru.rashody.app.util.ExpenseFilter
import ru.rashody.app.util.MoneyFormat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.ZoneId

data class HomeUiState(
    val monthSpent: Long = 0,
    val days: List<DayExpenses> = emptyList(),
    /** Есть ли расходы вообще, без учёта поиска и фильтра (для «Ничего не найдено»). */
    val hasExpenses: Boolean = false
)

/** Напоминание «пора сделать копию данных» на главной. */
data class BackupReminder(
    /** Копий не было ни разу — текст «ещё не создавалась». */
    val neverBackedUp: Boolean
)

/** Главный экран и список расходов: сумма за месяц и список операций по дням. */
class HomeViewModel(private val container: AppContainer) : ExpenseEditingViewModel(container) {

    private val zone: ZoneId = ZoneId.systemDefault()

    /** Границы месяца берутся заново при смене суток, а не один раз при создании. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val monthSpent: Flow<Long> =
        DateUtils.todayFlow(zone).flatMapLatest { today ->
            val month = java.time.YearMonth.from(today)
            container.expenseRepository.observeTotalBetween(
                DateUtils.monthStartMillis(month, zone),
                DateUtils.monthStartMillis(month.plusMonths(1), zone)
            )
        }

    // Поиск и фильтр в «Расходах»: подстрока в заметке и выбранная категория.
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _categoryFilter = MutableStateFlow<Long?>(null)
    val categoryFilter: StateFlow<Long?> = _categoryFilter.asStateFlow()

    /** Лимит месяца из настроек, 0 — не задан. */
    val monthlyBudget: StateFlow<Long> =
        container.balanceRepository.monthlyBudget
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), 0L)

    val uiState: StateFlow<HomeUiState> = combine(
        monthSpent,
        container.expenseRepository.observeAllWithCategory(),
        _searchQuery,
        _categoryFilter
    ) { monthSpent, expenses, query, categoryId ->
        HomeUiState(
            monthSpent = monthSpent,
            hasExpenses = expenses.isNotEmpty(),
            days = DateUtils.groupExpensesByDay(
                ExpenseFilter.apply(expenses, query, categoryId), zone
            )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUiState())

    /**
     * Напоминание о резервной копии: данные есть, а копии не было месяц
     * (или никогда). «Позже» прячет его на месяц.
     */
    val backupReminder: StateFlow<BackupReminder?> = combine(
        container.backupRepository.lastBackupAt,
        container.backupRepository.reminderSnoozeUntil,
        container.expenseRepository.observeAllWithCategory()
    ) { lastBackupAt, snoozeUntil, expenses ->
        val now = System.currentTimeMillis()
        val firstExpenseAt = expenses.minOfOrNull { it.expense.date } ?: 0L
        if (BackupPolicy.isReminderDue(lastBackupAt, firstExpenseAt, snoozeUntil, now)) {
            BackupReminder(neverBackedUp = lastBackupAt <= 0)
        } else {
            null
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _repeatMessage = MutableStateFlow<String?>(null)
    val repeatMessage: StateFlow<String?> = _repeatMessage.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setCategoryFilter(categoryId: Long?) {
        _categoryFilter.value = categoryId
    }

    /** «Повторить»: копия расхода сегодняшней датой (сумма, категория, заметка, человек). */
    fun repeatExpense(item: ExpenseWithCategory) {
        viewModelScope.launch {
            val expense = item.expense
            container.expenseRepository.add(
                amountKopecks = expense.amount,
                categoryId = expense.categoryId,
                dateMillis = DateUtils.todayMillis(zone),
                note = expense.note,
                personId = expense.personId
            )
            _repeatMessage.value = "Повторено: ${MoneyFormat.formatRub(expense.amount)} · сегодня"
        }
    }

    fun onRepeatMessageShown() {
        _repeatMessage.value = null
    }

    /** «Позже» на напоминании о копии: спрятать его на месяц. */
    fun snoozeBackupReminder() {
        viewModelScope.launch { container.backupRepository.snoozeReminder() }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FinansApp
                HomeViewModel(app.container)
            }
        }
    }
}
