package ru.rashody.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Person
import ru.rashody.app.data.db.entity.PlannedExpense
import kotlinx.coroutines.flow.Flow

/** Запланированный расход вместе со своей категорией и человеком (для отображения в списке). */
data class PlannedWithCategory(
    @Embedded val planned: PlannedExpense,
    @Relation(parentColumn = "categoryId", entityColumn = "id") val category: Category?,
    @Relation(parentColumn = "personId", entityColumn = "id") val person: Person? = null
)

@Dao
interface PlannedExpenseDao {

    @Insert
    suspend fun insert(planned: PlannedExpense): Long

    @Update
    suspend fun update(planned: PlannedExpense)

    @Delete
    suspend fun delete(planned: PlannedExpense)

    @Transaction
    @Query("SELECT * FROM planned_expenses ORDER BY date ASC, id ASC")
    fun observeAllWithCategory(): Flow<List<PlannedWithCategory>>

    /** Все планы по возрастанию даты списания (для обработки наступивших списаний). */
    @Transaction
    @Query("SELECT * FROM planned_expenses ORDER BY date ASC, id ASC")
    suspend fun getAll(): List<PlannedExpense>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM planned_expenses WHERE date >= :from AND date < :to")
    fun observeTotalBetween(from: Long, to: Long): Flow<Long>

    /** Живой счётчик планов по каждому человеку (для справочника «Люди»). */
    @Query("SELECT personId, COUNT(*) as count FROM planned_expenses WHERE personId IS NOT NULL GROUP BY personId")
    fun observePersonCounts(): Flow<List<PersonCount>>

    /** Полная очистка таблицы (импорт JSON в режиме «Заменить»). */
    @Query("DELETE FROM planned_expenses")
    suspend fun deleteAll()
}
