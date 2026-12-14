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
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.Person
import kotlinx.coroutines.flow.Flow

/** Расход вместе со своей категорией и человеком (для отображения в списке). */
data class ExpenseWithCategory(
    @Embedded val expense: Expense,
    @Relation(parentColumn = "categoryId", entityColumn = "id") val category: Category?,
    @Relation(parentColumn = "personId", entityColumn = "id") val person: Person? = null
)

/** Количество операций по категории. */
data class CategoryCount(
    val categoryId: Long,
    val count: Int
)

@Dao
interface ExpenseDao {

    @Insert
    suspend fun insert(expense: Expense): Long

    @Update
    suspend fun update(expense: Expense)

    @Delete
    suspend fun delete(expense: Expense)

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY date DESC, id DESC")
    fun observeAllWithCategory(): Flow<List<ExpenseWithCategory>>

    @Transaction
    @Query("SELECT * FROM expenses ORDER BY date ASC, id ASC")
    suspend fun getAllWithCategory(): List<ExpenseWithCategory>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses")
    fun observeTotal(): Flow<Long>

    @Query("SELECT COALESCE(SUM(amount), 0) FROM expenses WHERE date >= :from AND date < :to")
    fun observeTotalBetween(from: Long, to: Long): Flow<Long>

    @Query("SELECT categoryId, COUNT(*) as count FROM expenses GROUP BY categoryId")
    fun observeCounts(): Flow<List<CategoryCount>>

    @Query("SELECT COUNT(*) FROM expenses WHERE categoryId = :categoryId")
    suspend fun countByCategory(categoryId: Long): Int

    /** Живой счётчик операций по каждому человеку (для справочника «Люди»). */
    @Query("SELECT personId, COUNT(*) as count FROM expenses WHERE personId IS NOT NULL GROUP BY personId")
    fun observePersonCounts(): Flow<List<PersonCount>>

    /** Полная очистка таблицы (импорт JSON в режиме «Заменить»). */
    @Query("DELETE FROM expenses")
    suspend fun deleteAll()
}
