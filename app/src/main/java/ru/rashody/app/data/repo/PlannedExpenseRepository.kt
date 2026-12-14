package ru.rashody.app.data.repo

import androidx.room.withTransaction
import ru.rashody.app.data.db.AppDatabase
import ru.rashody.app.data.db.ExpenseDao
import ru.rashody.app.data.db.PersonCount
import ru.rashody.app.data.db.PlannedExpenseDao
import ru.rashody.app.data.db.PlannedWithCategory
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.PlannedExpense
import ru.rashody.app.util.DateUtils
import ru.rashody.app.util.Periodicity
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.Flow

/**
 * Доступ к запланированным расходам и их списание:
 * когда наступает дата, план превращается в обычный расход.
 */
class PlannedExpenseRepository(
    private val db: AppDatabase,
    private val dao: PlannedExpenseDao,
    private val expenseDao: ExpenseDao
) {
    private val zone: ZoneId = ZoneId.systemDefault()

    fun observeAllWithCategory(): Flow<List<PlannedWithCategory>> =
        dao.observeAllWithCategory()

    fun observeTotalBetween(from: Long, to: Long): Flow<Long> =
        dao.observeTotalBetween(from, to)

    /** Живой счётчик планов по каждому человеку (для справочника «Люди»). */
    fun observePersonCounts(): Flow<List<PersonCount>> = dao.observePersonCounts()

    suspend fun add(
        amountKopecks: Long,
        categoryId: Long,
        dateMillis: Long,
        periodicity: Periodicity,
        note: String?,
        personId: Long? = null
    ) = dao.insert(
        PlannedExpense(
            amount = amountKopecks,
            categoryId = categoryId,
            date = dateMillis,
            periodicity = periodicity,
            note = note,
            personId = personId
        )
    )

    suspend fun update(planned: PlannedExpense) = dao.update(planned)

    suspend fun delete(planned: PlannedExpense) = dao.delete(planned)

    /** Все планы по возрастанию даты — для резервной копии. */
    suspend fun getAllSnapshot(): List<PlannedExpense> = dao.getAll()

    /**
     * Проводит все наступившие списания (дата плана не позже [today]):
     * создаёт обычный расход на дату списания, периодичный план сдвигается
     * на следующий период (пропущенные списания проводятся все),
     * однократный — удаляется после списания.
     */
    suspend fun processDue(today: LocalDate) = db.withTransaction {
        dao.getAll().forEach { plan ->
            var next = DateUtils.toLocalDate(plan.date, zone)
            if (next > today) return@forEach

            if (plan.periodicity == Periodicity.ONCE) {
                expenseDao.insert(
                    Expense(
                        amount = plan.amount,
                        categoryId = plan.categoryId,
                        date = plan.date,
                        note = plan.note,
                        personId = plan.personId
                    )
                )
                dao.delete(plan)
            } else {
                while (next <= today) {
                    expenseDao.insert(
                        Expense(
                            amount = plan.amount,
                            categoryId = plan.categoryId,
                            date = DateUtils.dayStartMillis(next, zone),
                            note = plan.note,
                            personId = plan.personId
                        )
                    )
                    next = plan.periodicity.nextDate(next)
                }
                dao.update(plan.copy(date = DateUtils.dayStartMillis(next, zone)))
            }
        }
    }
}
