package ru.rashody.app.util

import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset

class DateUtilsTest {

    private val zone: ZoneId = ZoneId.of("Europe/Moscow")

    private fun millisOf(date: LocalDate): Long =
        date.atStartOfDay(zone).toInstant().toEpochMilli()

    private fun expenseOn(date: LocalDate, amount: Long = 100, id: Long = 1): ExpenseWithCategory =
        ExpenseWithCategory(
            expense = Expense(id = id, amount = amount, categoryId = 1, date = millisOf(date)),
            category = Category(id = 1, name = "Тест", color = 0, emoji = "📦")
        )

    @Test
    fun dayHeader_today() {
        val today = LocalDate.of(2026, 11, 30)
        assertEquals("Сегодня", DateUtils.formatDayHeader(today, today))
    }

    @Test
    fun dayHeader_yesterday() {
        val today = LocalDate.of(2026, 11, 30)
        assertEquals("Вчера", DateUtils.formatDayHeader(today.minusDays(1), today))
    }

    @Test
    fun dayHeader_fullDate() {
        assertEquals(
            "30 ноября 2026",
            DateUtils.formatDayHeader(LocalDate.of(2026, 11, 30), LocalDate.of(2026, 11, 2))
        )
    }

    @Test
    fun monthStart_isFirstDayOfMonth() {
        val start = DateUtils.monthStartMillis(zone)
        val startLocalDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        assertEquals(1, startLocalDate.dayOfMonth)
        assertEquals(
            startLocalDate,
            LocalDate.now(zone).withDayOfMonth(1)
        )
    }

    @Test
    fun nextMonthStart_isExactlyOneMonthAfter() {
        val start = DateUtils.monthStartMillis(zone)
        val next = DateUtils.nextMonthStartMillis(zone)
        val startLocalDate = Instant.ofEpochMilli(start).atZone(zone).toLocalDate()
        val nextLocalDate = Instant.ofEpochMilli(next).atZone(zone).toLocalDate()
        assertEquals(startLocalDate.plusMonths(1), nextLocalDate)
    }

    @Test
    fun datePickerMillis_roundTripPreservesLocalDate() {
        val local = millisOf(LocalDate.of(2026, 11, 30))
        val utc = DateUtils.toDatePickerMillis(local, zone)

        // DatePicker хранит выбранную дату как начало суток в UTC.
        assertEquals(
            LocalDate.of(2026, 11, 30),
            Instant.ofEpochMilli(utc).atZone(ZoneOffset.UTC).toLocalDate()
        )
        // Обратное преобразование возвращает исходные локальные миллисекунды.
        assertEquals(local, DateUtils.fromDatePickerMillis(utc, zone))
    }

    @Test
    fun groupExpenses_emptyList() {
        assertEquals(emptyList<DayExpenses>(), DateUtils.groupExpensesByDay(emptyList(), zone))
    }

    @Test
    fun groupExpenses_byDayWithTotals() {
        val d1 = LocalDate.of(2026, 11, 30)
        val d2 = LocalDate.of(2026, 11, 29)
        val items = listOf(
            expenseOn(d1, amount = 200, id = 1),
            expenseOn(d1, amount = 300, id = 2),
            expenseOn(d2, amount = 150, id = 3)
        )
        val days = DateUtils.groupExpensesByDay(items, zone)

        assertEquals(2, days.size)
        assertEquals(d1, days[0].date)
        assertEquals(2, days[0].items.size)
        assertEquals(500, days[0].total)
        assertEquals(d2, days[1].date)
        assertEquals(150, days[1].total)
    }
}
