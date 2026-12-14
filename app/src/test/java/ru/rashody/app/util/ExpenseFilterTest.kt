package ru.rashody.app.util

import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import org.junit.Assert.assertEquals
import org.junit.Test

class ExpenseFilterTest {

    private fun record(
        id: Long,
        categoryId: Long,
        note: String?
    ): ExpenseWithCategory = ExpenseWithCategory(
        expense = Expense(
            id = id,
            amount = 100,
            categoryId = categoryId,
            date = 1_000L * id,
            note = note
        ),
        category = Category(id = categoryId, name = "Категория $categoryId", color = 0, emoji = "🏷")
    )

    private val items = listOf(
        record(1, 10, "Хлеб бородинский"),
        record(2, 20, null),
        record(3, 10, "ёжик"),
        record(4, 20, "Молоко")
    )

    @Test
    fun emptyQueryAndNoCategory_returnAll() {
        assertEquals(items, ExpenseFilter.apply(items, "", null))
        assertEquals(items, ExpenseFilter.apply(items, "   ", null))
    }

    @Test
    fun queryIgnoresCaseAndExtraSpaces() {
        assertEquals(listOf(items[0]), ExpenseFilter.apply(items, "  хлЕб ", null))
    }

    @Test
    fun queryMatchesSubstringOfNote() {
        assertEquals(listOf(items[3]), ExpenseFilter.apply(items, "МОЛОКО", null))
    }

    @Test
    fun queryHidesRecordsWithoutNote() {
        // «и» есть в «бородинском» и «ёжике», запись без заметки не подходит.
        assertEquals(listOf(items[0], items[2]), ExpenseFilter.apply(items, "и", null))
    }

    @Test
    fun categoryFilterKeepsRecordsWithoutNote() {
        assertEquals(listOf(items[1], items[3]), ExpenseFilter.apply(items, "", 20))
    }

    @Test
    fun queryAndCategoryCombine() {
        assertEquals(listOf(items[0]), ExpenseFilter.apply(items, "хлеб", 10))
        // Заметка подходит, но категория другая.
        assertEquals(emptyList<ExpenseWithCategory>(), ExpenseFilter.apply(items, "хлеб", 20))
    }

    @Test
    fun noMatchesGiveEmptyList() {
        assertEquals(emptyList<ExpenseWithCategory>(), ExpenseFilter.apply(items, "самолёт", null))
    }

    @Test
    fun emptyListStaysEmpty() {
        assertEquals(emptyList<ExpenseWithCategory>(), ExpenseFilter.apply(emptyList(), "", null))
        assertEquals(emptyList<ExpenseWithCategory>(), ExpenseFilter.apply(emptyList(), "хлеб", 10))
    }
}
