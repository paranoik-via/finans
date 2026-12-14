package ru.rashody.app.data.repo

import ru.rashody.app.data.db.CategoryCount
import ru.rashody.app.data.db.ExpenseDao
import ru.rashody.app.data.db.ExpenseWithCategory
import ru.rashody.app.data.db.PersonCount
import ru.rashody.app.data.db.entity.Expense
import kotlinx.coroutines.flow.Flow

/** Доступ к операциям расходов. */
class ExpenseRepository(private val dao: ExpenseDao) {

    fun observeAllWithCategory(): Flow<List<ExpenseWithCategory>> =
        dao.observeAllWithCategory()

    fun observeTotal(): Flow<Long> = dao.observeTotal()

    fun observeTotalBetween(from: Long, to: Long): Flow<Long> =
        dao.observeTotalBetween(from, to)

    fun observeCategoryCounts(): Flow<List<CategoryCount>> = dao.observeCounts()

    fun observePersonCounts(): Flow<List<PersonCount>> = dao.observePersonCounts()

    suspend fun add(
        amountKopecks: Long,
        categoryId: Long,
        dateMillis: Long,
        note: String?,
        personId: Long? = null
    ) =
        dao.insert(
            Expense(
                amount = amountKopecks,
                categoryId = categoryId,
                date = dateMillis,
                note = note,
                personId = personId
            )
        )

    suspend fun update(expense: Expense) = dao.update(expense)

    suspend fun delete(expense: Expense) = dao.delete(expense)

    suspend fun countByCategory(categoryId: Long): Int = dao.countByCategory(categoryId)

    suspend fun getAllSnapshot(): List<ExpenseWithCategory> = dao.getAllWithCategory()
}
