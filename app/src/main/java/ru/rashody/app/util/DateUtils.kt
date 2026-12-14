package ru.rashody.app.util

import ru.rashody.app.data.db.ExpenseWithCategory
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

/** Расходы одного дня (список отсортирован по убыванию даты). */
data class DayExpenses(
    val date: LocalDate,
    val total: Long,
    val items: List<ExpenseWithCategory>
)

/** Работа с датами и группировка расходов по дням. */
object DateUtils {

    private val RU_FULL_FORMAT: DateTimeFormatter =
        DateTimeFormatter.ofPattern("d MMMM yyyy", Locale("ru"))

    /** Начало текущего месяца в миллисекундах эпохи. */
    fun monthStartMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zone).withDayOfMonth(1).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Начало заданного месяца в миллисекундах эпохи. */
    fun monthStartMillis(month: java.time.YearMonth, zone: ZoneId = ZoneId.systemDefault()): Long =
        month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Начало следующего месяца в миллисекундах эпохи. */
    fun nextMonthStartMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zone).withDayOfMonth(1).plusMonths(1)
            .atStartOfDay(zone).toInstant().toEpochMilli()

    /** Начало текущего дня в миллисекундах эпохи. */
    fun todayMillis(zone: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.now(zone).atStartOfDay(zone).toInstant().toEpochMilli()

    /** Начало заданного дня в миллисекундах эпохи. */
    fun dayStartMillis(date: LocalDate, zone: ZoneId = ZoneId.systemDefault()): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    fun toLocalDate(millis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(millis).atZone(zone).toLocalDate()

    /** «Сегодня», «Вчера» или «30 ноября 2026». */
    fun formatDayHeader(date: LocalDate, today: LocalDate = LocalDate.now()): String =
        when (date) {
            today -> "Сегодня"
            today.minusDays(1) -> "Вчера"
            else -> date.format(RU_FULL_FORMAT)
        }

    /** «Сегодня», «Завтра» или «5 января 2027» — дата запланированного списания. */
    fun formatPlannedDate(date: LocalDate, today: LocalDate = LocalDate.now()): String =
        when (date) {
            today -> "Сегодня"
            today.plusDays(1) -> "Завтра"
            else -> date.format(RU_FULL_FORMAT)
        }

    /** Локальные миллисекунды → UTC-миллисекунды для Material DatePicker. */
    fun toDatePickerMillis(localMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        toLocalDate(localMillis, zone).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    /** Текущая дата; повторно выдаётся в начале следующих суток. */
    fun todayFlow(zone: ZoneId = ZoneId.systemDefault()): Flow<LocalDate> = flow {
        while (true) {
            val today = LocalDate.now(zone)
            emit(today)
            val nextMidnight = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
            delay(nextMidnight - System.currentTimeMillis())
        }
    }

    /** UTC-миллисекунды из Material DatePicker → локальная дата. */
    fun datePickerToLocalDate(utcMillis: Long, zone: ZoneId = ZoneId.systemDefault()): LocalDate =
        Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()

    /** UTC-миллисекунды из Material DatePicker → локальные миллисекунды. */
    fun fromDatePickerMillis(utcMillis: Long, zone: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
            .atStartOfDay(zone).toInstant().toEpochMilli()

    /**
     * Группирует отсортированный по убыванию список расходов по дням,
     * сохраняя исходный порядок внутри дня.
     */
    fun groupExpensesByDay(
        items: List<ExpenseWithCategory>,
        zone: ZoneId = ZoneId.systemDefault()
    ): List<DayExpenses> {
        if (items.isEmpty()) return emptyList()
        val result = ArrayList<DayExpenses>()
        var currentDay: LocalDate? = null
        val dayItems = ArrayList<ExpenseWithCategory>()
        var dayTotal = 0L

        fun flush() {
            currentDay?.let { day ->
                result.add(DayExpenses(day, dayTotal, dayItems.toList()))
            }
        }

        for (item in items) {
            val day = toLocalDate(item.expense.date, zone)
            if (day != currentDay) {
                flush()
                currentDay = day
                dayItems.clear()
                dayTotal = 0L
            }
            dayItems.add(item)
            dayTotal += item.expense.amount
        }
        flush()
        return result
    }
}
