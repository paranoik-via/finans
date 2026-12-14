package ru.rashody.app.data.export

import android.content.Context
import android.net.Uri
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.IOException

/** Полный снимок данных приложения для резервной копии. */
@Serializable
data class ExportSnapshot(
    val version: Int = 3,
    val startingBalance: Long,
    val categories: List<CategoryDto>,
    val expenses: List<ExpenseDto>,
    /** Справочник «Люди» (появился в версии 2; в старых файлах отсутствует). */
    val persons: List<PersonDto> = emptyList(),
    /** Планы (появились в версии 3; в старых файлах отсутствуют). */
    val planned: List<PlannedDto> = emptyList()
)

@Serializable
data class CategoryDto(
    val id: Long,
    val name: String,
    val color: Int,
    val emoji: String
)

@Serializable
data class PersonDto(
    val id: Long,
    val name: String,
    val emoji: String
)

@Serializable
data class ExpenseDto(
    val id: Long,
    val amount: Long,
    val categoryId: Long,
    val date: Long,
    val note: String? = null,
    /** Человек «кто тратит» — id из persons файла (версия 2). */
    val personId: Long? = null
)

@Serializable
data class PlannedDto(
    val id: Long,
    val amount: Long,
    val categoryId: Long,
    val date: Long,
    /** Имя константы Periodicity: ONCE, DAILY, WEEKLY, MONTHLY, YEARLY. */
    val periodicity: String,
    val note: String? = null,
    val personId: Long? = null
)

/** Экспортирует все данные (баланс, категории, люди, расходы, планы) в JSON-файл по Uri. */
class JsonExporter(
    private val context: Context,
    private val expenseRepository: ru.rashody.app.data.repo.ExpenseRepository,
    private val categoryRepository: ru.rashody.app.data.repo.CategoryRepository,
    private val personRepository: ru.rashody.app.data.repo.PersonRepository,
    private val plannedRepository: ru.rashody.app.data.repo.PlannedExpenseRepository,
    private val balanceRepository: ru.rashody.app.data.repo.BalanceRepository
) {

    suspend fun export(uri: Uri) {
        val snapshot = ExportSnapshot(
            startingBalance = balanceRepository.getStartingBalance(),
            categories = categoryRepository.getAll().map {
                CategoryDto(it.id, it.name, it.color, it.emoji)
            },
            persons = personRepository.getAll().map {
                PersonDto(it.id, it.name, it.emoji)
            },
            planned = plannedRepository.getAllSnapshot().map {
                PlannedDto(
                    id = it.id,
                    amount = it.amount,
                    categoryId = it.categoryId,
                    date = it.date,
                    periodicity = it.periodicity.name,
                    note = it.note,
                    personId = it.personId
                )
            },
            expenses = expenseRepository.getAllSnapshot().map {
                ExpenseDto(
                    id = it.expense.id,
                    amount = it.expense.amount,
                    categoryId = it.expense.categoryId,
                    date = it.expense.date,
                    note = it.expense.note,
                    personId = it.expense.personId
                )
            }
        )
        val json = Json { prettyPrint = true }.encodeToString(snapshot)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(json.toByteArray(Charsets.UTF_8))
        } ?: throw IOException("Не удалось открыть файл для записи")
    }
}
