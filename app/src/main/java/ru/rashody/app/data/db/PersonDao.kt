package ru.rashody.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import ru.rashody.app.data.db.entity.Person
import kotlinx.coroutines.flow.Flow

/** Количество операций по человеку. */
data class PersonCount(
    val personId: Long,
    val count: Int
)

@Dao
interface PersonDao {

    @Insert
    suspend fun insert(person: Person): Long

    @Update
    suspend fun update(person: Person)

    @Delete
    suspend fun delete(person: Person)

    @Query("SELECT * FROM persons ORDER BY name COLLATE NOCASE ASC")
    fun observeAll(): Flow<List<Person>>

    @Query("SELECT * FROM persons ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAll(): List<Person>

    @Query("SELECT COUNT(*) FROM expenses WHERE personId = :personId")
    suspend fun expenseCount(personId: Long): Int

    @Query("SELECT COUNT(*) FROM planned_expenses WHERE personId = :personId")
    suspend fun planCount(personId: Long): Int

    /** Полная очистка таблицы (импорт JSON в режиме «Заменить»). */
    @Query("DELETE FROM persons")
    suspend fun deleteAll()
}
