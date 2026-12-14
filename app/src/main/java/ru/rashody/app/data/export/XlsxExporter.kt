package ru.rashody.app.data.export

import android.content.Context
import android.net.Uri
import ru.rashody.app.data.repo.CategoryRepository
import ru.rashody.app.data.repo.ExpenseRepository
import ru.rashody.app.data.repo.PersonRepository
import ru.rashody.app.data.xlsx.XlsxCell
import ru.rashody.app.data.xlsx.XlsxWriter
import ru.rashody.app.util.DateUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Экспортирует все расходы в таблицу .xlsx — в формате, который принимает
 * «Импорт из Excel» (столбцы «Дата», «Сумма», «Категория», «Заметка»,
 * «Кто» — человек, если отмечен).
 */
class XlsxExporter(
    private val context: Context,
    private val expenseRepository: ExpenseRepository,
    private val categoryRepository: CategoryRepository,
    private val personRepository: PersonRepository
) {

    suspend fun export(uri: Uri): Unit = withContext(Dispatchers.IO) {
        val categories = categoryRepository.getAll().associateBy { it.id }
        val persons = personRepository.getAll().associateBy { it.id }
        val rows = expenseRepository.getAllSnapshot().map { item ->
            listOf<XlsxCell?>(
                XlsxCell.Date(DateUtils.toLocalDate(item.expense.date)),
                XlsxCell.Number(item.expense.amount / 100.0),
                XlsxCell.Text(item.category?.name ?: categories[item.expense.categoryId]?.name ?: ""),
                item.expense.note?.let { XlsxCell.Text(it) },
                item.expense.personId
                    ?.let { persons[it] }
                    ?.let { XlsxCell.Text(it.name) }
            )
        }
        val header = listOf("Дата", "Сумма", "Категория", "Заметка", "Кто")
            .map { XlsxCell.Text(it) }
        val bytes = XlsxWriter.write("Расходы", listOf(header) + rows, COLUMN_WIDTHS)
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(bytes)
        } ?: throw IOException("Не удалось открыть файл для записи")
    }

    private companion object {
        val COLUMN_WIDTHS = intArrayOf(12, 14, 20, 40, 16)
    }
}
