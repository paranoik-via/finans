package ru.rashody.app.ui.report

import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import ru.rashody.app.AppContainer
import ru.rashody.app.FinansApp
import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.ui.expense.ExpenseEditingViewModel
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.ReportBucket
import ru.rashody.app.util.CategoryTotal
import ru.rashody.app.util.PersonTotal
import ru.rashody.app.util.ReportPeriod
import ru.rashody.app.util.ReportUtils
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.util.Locale

data class ReportUiState(
    val period: ReportPeriod = ReportPeriod.Month(YearMonth.now()),
    val title: String = "",
    val total: Long = 0,
    val count: Int = 0,
    val avgPerDay: Long = 0,
    val deltaPercent: Double? = null,
    val hasPrevious: Boolean = false,
    val buckets: List<ReportBucket> = emptyList(),
    val categories: List<CategoryTotal> = emptyList(),
    /** Записи периода — раскрываются под своей категорией, тап открывает лист расхода. */
    val records: List<ExpenseWithCategory> = emptyList(),
    /** Разбивка периода по людям «кто тратит» (режим «По людям»). */
    val persons: List<PersonTotal> = emptyList(),
    val stacked: Boolean = false,
    /** Разбивка списка и графика по людям вместо категорий. */
    val byPerson: Boolean = false,
    val canGoForward: Boolean = false
)

/** Режим выбора периода. */
enum class ReportMode { MONTH, YEAR, RANGE }

class ReportViewModel(container: AppContainer) : ExpenseEditingViewModel(container) {

    private val zone: ZoneId = ZoneId.systemDefault()

    private val period = MutableStateFlow<ReportPeriod>(ReportPeriod.Month(YearMonth.now(zone)))
    private val stacked = MutableStateFlow(false)
    private val byPerson = MutableStateFlow(false)

    val uiState: StateFlow<ReportUiState> = combine(
        period,
        stacked,
        byPerson,
        DateUtils.todayFlow(zone),
        container.expenseRepository.observeAllWithCategory()
    ) { selected, isStacked, isByPerson, today, expenses ->
        val report = ReportUtils.build(selected, expenses, today, zone)
        val previous = ReportUtils.build(ReportUtils.shift(selected, -1), expenses, today, zone)
        val delta = if (previous.total > 0) {
            (report.total - previous.total).toDouble() / previous.total * 100
        } else {
            null
        }
        ReportUiState(
            period = selected,
            title = ReportUtils.title(selected),
            total = report.total,
            count = report.count,
            avgPerDay = if (report.days > 0) report.total / report.days else 0L,
            deltaPercent = delta,
            hasPrevious = previous.total > 0,
            buckets = report.buckets,
            categories = report.categories,
            records = report.records,
            persons = ReportUtils.groupByPerson(report.records),
            stacked = isStacked && !isByPerson,
            byPerson = isByPerson,
            canGoForward = ReportUtils.canGoForward(selected, today)
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportUiState())

    fun setMode(mode: ReportMode) {
        val today = LocalDate.now(zone)
        period.value = when (mode) {
            ReportMode.MONTH ->
                (period.value as? ReportPeriod.Month) ?: ReportPeriod.Month(YearMonth.from(today))
            ReportMode.YEAR ->
                (period.value as? ReportPeriod.Year) ?: ReportPeriod.Year(today.year)
            ReportMode.RANGE ->
                (period.value as? ReportPeriod.Range)
                    ?: ReportPeriod.Range(today.minusDays(29), today)
        }
    }

    fun setRange(from: LocalDate, to: LocalDate) {
        period.value = ReportPeriod.Range(from, to)
    }

    fun shift(direction: Int) {
        val target = ReportUtils.shift(period.value, direction)
        if (direction < 0 || ReportUtils.canGoForward(period.value, LocalDate.now(zone))) {
            period.value = target
        }
    }

    fun setStacked(value: Boolean) {
        stacked.value = value
        if (value) byPerson.value = false
    }

    /** Режим разбивки «По людям»: график однотонный, список — по людям. */
    fun setByPerson(value: Boolean) {
        byPerson.value = value
        if (value) stacked.value = false
    }

    companion object {
        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as FinansApp
                ReportViewModel(app.container)
            }
        }
    }
}

/** «+12,5 %» / «−3,0 %». */
fun formatDelta(percent: Double): String =
    String.format(Locale("ru"), "%+.1f %%", percent).replace('-', '−')
