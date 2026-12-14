package ru.rashody.app.ui.planned

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.rashody.app.AppContainer
import ru.rashody.app.FinansApp
import ru.rashody.app.data.db.PlannedWithCategory
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Person
import ru.rashody.app.data.db.entity.PlannedExpense
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.Periodicity
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PlansUiState(
    val monthPlanned: Long = 0,
    val items: List<PlannedWithCategory> = emptyList()
)

/** Состояние нижнего листа добавления/редактирования плана. */
sealed interface PlannedSheetState {
    data object Closed : PlannedSheetState
    data class Open(val editing: PlannedWithCategory?) : PlannedSheetState
}

class PlansViewModel(private val container: AppContainer) : ViewModel() {

    private val zone: ZoneId = ZoneId.systemDefault()

    /** Границы месяца берутся заново при смене суток, а не один раз при создании. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val monthPlanned: Flow<Long> =
        DateUtils.todayFlow(zone).flatMapLatest { today ->
            val month = YearMonth.from(today)
            container.plannedRepository.observeTotalBetween(
                DateUtils.monthStartMillis(month, zone),
                DateUtils.monthStartMillis(month.plusMonths(1), zone)
            )
        }

    val uiState: StateFlow<PlansUiState> = combine(
        monthPlanned,
        container.plannedRepository.observeAllWithCategory()
    ) { monthPlanned, items ->
        PlansUiState(
            monthPlanned = monthPlanned,
            items = items
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PlansUiState())

    val categories: StateFlow<List<Category>> =
        container.categoryRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val persons: StateFlow<List<Person>> =
        container.personRepository.observeAll()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _sheetState = MutableStateFlow<PlannedSheetState>(PlannedSheetState.Closed)
    val sheetState: StateFlow<PlannedSheetState> = _sheetState.asStateFlow()

    fun openAddSheet() {
        _sheetState.value = PlannedSheetState.Open(null)
    }

    fun openEditSheet(item: PlannedWithCategory) {
        _sheetState.value = PlannedSheetState.Open(item)
    }

    fun closeSheet() {
        _sheetState.value = PlannedSheetState.Closed
    }

    fun savePlanned(
        amountKopecks: Long,
        categoryId: Long,
        dateMillis: Long,
        periodicity: Periodicity,
        note: String?,
        personId: Long?
    ) {
        viewModelScope.launch {
            val editing = (_sheetState.value as? PlannedSheetState.Open)
                ?.editing?.planned
            if (editing == null) {
                container.plannedRepository.add(
                    amountKopecks, categoryId, dateMillis, periodicity, note, personId
                )
            } else {
                container.plannedRepository.update(
                    editing.copy(
                        amount = amountKopecks,
                        categoryId = categoryId,
                        date = dateMillis,
                        periodicity = periodicity,
                        note = note,
                        personId = personId
                    )
                )
            }
            // Если дата списания уже наступила — провести списание сразу,
            // а не ждать следующего запуска приложения.
            container.plannedRepository.processDue(LocalDate.now(zone))
            closeSheet()
        }
    }

    fun deletePlanned(planned: PlannedExpense) {
        viewModelScope.launch {
            container.plannedRepository.delete(planned)
            closeSheet()
        }
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FinansApp
                PlansViewModel(app.container)
            }
        }
    }
}
