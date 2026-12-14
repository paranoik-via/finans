package ru.rashody.app.util

import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.Person
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReportUtilsPersonTest {

    private val son = Person(id = 1, name = "Сын", emoji = "👦")
    private val me = Person(id = 2, name = "Я", emoji = "🙂")

    private fun record(
        amount: Long,
        person: Person?,
        note: String? = null
    ): ExpenseWithCategory = ExpenseWithCategory(
        expense = Expense(
            amount = amount,
            categoryId = 10,
            date = 1_000L,
            note = note,
            personId = person?.id
        ),
        category = Category(id = 10, name = "Обучение", color = 0, emoji = "📚"),
        person = person
    )

    @Test
    fun groupByPerson_sumsCountsAndSortsByAmount() {
        val totals = ReportUtils.groupByPerson(
            listOf(
                record(100, me),
                record(300, son),
                record(50, son, note = "Секция"),
                record(200, me)
            )
        )
        assertEquals(2, totals.size)
        assertEquals(son, totals[0].person)
        assertEquals(350, totals[0].total)
        assertEquals(2, totals[0].count)
        assertEquals(me, totals[1].person)
        assertEquals(300, totals[1].total)
        assertEquals(2, totals[1].count)
    }

    @Test
    fun groupByPerson_unmarkedGoToNullPersonRow() {
        val totals = ReportUtils.groupByPerson(
            listOf(record(100, null), record(25, son))
        )
        assertEquals(2, totals.size)
        // По убыванию суммы: без отметки 100, «Сын» 25.
        assertNull(totals[0].person)
        assertEquals(100, totals[0].total)
        assertEquals(1, totals[0].count)
        assertEquals(son, totals[1].person)
        assertEquals(25, totals[1].total)
    }

    @Test
    fun groupByPerson_emptyRecordsGiveEmptyList() {
        assertEquals(emptyList<PersonTotal>(), ReportUtils.groupByPerson(emptyList()))
    }

    @Test
    fun groupByPerson_allMarked_noUnmarkedRow() {
        // «Я» 20 ₽ больше «Сына» 10 ₽ — он и первый.
        val totals = ReportUtils.groupByPerson(listOf(record(10, son), record(20, me)))
        assertEquals(2, totals.size)
        assertEquals(listOf(me.id, son.id), totals.map { it.person?.id })
    }
}
