package ru.rashody.app.data.export

import android.content.Context
import android.net.Uri
import androidx.room.withTransaction
import ru.rashody.app.data.db.AppDatabase
import ru.rashody.app.data.db.entity.Category
import ru.rashody.app.data.db.entity.Expense
import ru.rashody.app.data.db.entity.Person
import ru.rashody.app.data.db.entity.PlannedExpense
import ru.rashody.app.data.repo.BalanceRepository
import ru.rashody.app.util.Periodicity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.IOException

/** Как загружать резервную копию поверх текущих данных. */
enum class ImportMode {
    /** Добавить расходы и недостающие категории и людей, повторы пропустить. */
    MERGE,

    /** Удалить текущие данные (включая планы — их в резервной копии нет) и загрузить всё из файла. */
    REPLACE
}

/** Итог импорта JSON-резервной копии. */
data class JsonImportResult(
    val mode: ImportMode,
    val imported: Int,
    val duplicates: Int,
    val invalid: Int,
    val total: Int,
    val categoriesAdded: Int,
    val personsAdded: Int,
    val balanceSet: Boolean,
    /** Планы из файла, восстановленные режимом «Заменить». */
    val plansRestored: Int = 0,
    /** Планы, пропущенные из-за ошибок (нет категории, незнакомая периодичность). */
    val plansSkipped: Int = 0
)

/**
 * Импорт данных из JSON-файла, который создаёт [JsonExporter]
 * («Экспорт данных»). Операция атомарна: при любой ошибке база
 * остаётся без изменений.
 */
class JsonImporter(
    private val context: Context,
    private val db: AppDatabase,
    private val balanceRepository: BalanceRepository
) {

    suspend fun import(uri: Uri, mode: ImportMode): JsonImportResult = withContext(Dispatchers.IO) {
        val snapshot = readSnapshot(uri)
        val counts = db.withTransaction {
            if (mode == ImportMode.REPLACE) {
                db.expenseDao().deleteAll()
                // Планов в резервной копии нет, а оставшиеся планы не дали бы
                // удалить категории и людей, на которые те ссылаются.
                db.plannedExpenseDao().deleteAll()
                db.categoryDao().deleteAll()
                db.personDao().deleteAll()
            }

            // Категории файла: существующие подбираются по имени, недостающие создаются.
            val byName = HashMap<String, Category>()
            db.categoryDao().getAll().forEach { byName[it.name.lowercase()] = it }
            var categoriesAdded = 0
            val bySnapshotId = HashMap<Long, Category>()
            snapshot.categories.forEach { dto ->
                val name = dto.name.trim()
                if (name.isEmpty()) return@forEach
                val category = byName.getOrPut(name.lowercase()) {
                    val saved = Category(
                        name = name,
                        color = if (dto.color == 0) DEFAULT_COLOR else dto.color,
                        emoji = dto.emoji.ifBlank { DEFAULT_EMOJI }
                    ).let { fresh -> fresh.copy(id = db.categoryDao().insert(fresh)) }
                    categoriesAdded++
                    saved
                }
                bySnapshotId[dto.id] = category
            }

            // Люди файла — так же по имени (в старых файлах раздела нет,
            // отметки у расходов остаются пустыми).
            val personByName = HashMap<String, Person>()
            db.personDao().getAll().forEach { personByName[it.name.lowercase()] = it }
            var personsAdded = 0
            val personBySnapshotId = HashMap<Long, Person>()
            snapshot.persons.forEach { dto ->
                val name = dto.name.trim()
                if (name.isEmpty()) return@forEach
                val person = personByName.getOrPut(name.lowercase()) {
                    val saved = Person(
                        name = name,
                        emoji = dto.emoji.ifBlank { DEFAULT_PERSON_EMOJI }
                    ).let { fresh -> fresh.copy(id = db.personDao().insert(fresh)) }
                    personsAdded++
                    saved
                }
                personBySnapshotId[dto.id] = person
            }

            // Существующие расходы — с количеством одинаковых: три одинаковые
            // записи файла добавятся, только если таких в базе меньше трёх.
            // Одинаковые записи внутри одного файла — разные записи:
            // экспорт должен восстанавливаться без потерь.
            val existing = HashMap<List<Any?>, Int>()
            if (mode == ImportMode.MERGE) {
                db.expenseDao().getAllWithCategory().forEach { item ->
                    val key = listOf(
                        item.expense.date, item.expense.amount,
                        item.expense.categoryId, item.expense.note.orEmpty(),
                        item.expense.personId
                    )
                    existing[key] = (existing[key] ?: 0) + 1
                }
            }
            var imported = 0
            var duplicates = 0
            var invalid = 0

            snapshot.expenses.forEach { dto ->
                val category = bySnapshotId[dto.categoryId]
                if (dto.amount <= 0 || category == null) {
                    invalid++
                    return@forEach
                }
                // Отметка «кто тратит» — необязательная: если человека
                // из файла в базе нет (например, его удалили из копии руками),
                // расход загружается просто без отметки.
                val personId = dto.personId?.let { personBySnapshotId[it]?.id }
                // Повтор — запись файла, для которой в базе ещё есть
                // несовпавшая такая же; одинаковые записи файла — разные.
                val key = listOf<Any?>(
                    dto.date, dto.amount, category.id, dto.note.orEmpty(), personId
                )
                val have = existing[key] ?: 0
                if (have > 0) {
                    existing[key] = have - 1
                    duplicates++
                } else {
                    db.expenseDao().insert(
                        Expense(
                            amount = dto.amount,
                            categoryId = category.id,
                            date = dto.date,
                            note = dto.note,
                            personId = personId
                        )
                    )
                    imported++
                }
            }

            // Планы из файла восстанавливает только «Заменить»: таблица
            // очищена выше. В старых копиях (до версии 3) планов нет —
            // восстановится 0. «Объединить» планы не трогает.
            var plansRestored = 0
            var plansSkipped = 0
            if (mode == ImportMode.REPLACE) {
                snapshot.planned.forEach { dto ->
                    val category = bySnapshotId[dto.categoryId]
                    val periodicity = runCatching { Periodicity.valueOf(dto.periodicity) }
                        .getOrNull()
                    if (dto.amount <= 0 || category == null || periodicity == null) {
                        plansSkipped++
                        return@forEach
                    }
                    db.plannedExpenseDao().insert(
                        PlannedExpense(
                            amount = dto.amount,
                            categoryId = category.id,
                            date = dto.date,
                            periodicity = periodicity,
                            note = dto.note,
                            personId = dto.personId?.let { personBySnapshotId[it]?.id }
                        )
                    )
                    plansRestored++
                }
            }
            Counts(
                imported, duplicates, invalid, categoriesAdded, personsAdded,
                plansRestored, plansSkipped
            )
        }

        // Начальный баланс — вне транзакции базы: он хранится в DataStore.
        // «Заменить» — восстановить из файла, «Объединить» — не трогать.
        val balanceSet = mode == ImportMode.REPLACE
        if (balanceSet) balanceRepository.setStartingBalance(snapshot.startingBalance)

        JsonImportResult(
            mode = mode,
            imported = counts.imported,
            duplicates = counts.duplicates,
            invalid = counts.invalid,
            total = snapshot.expenses.size,
            categoriesAdded = counts.categoriesAdded,
            personsAdded = counts.personsAdded,
            balanceSet = balanceSet,
            plansRestored = counts.plansRestored,
            plansSkipped = counts.plansSkipped
        )
    }

    /** Счётчики одной операции импорта. */
    private data class Counts(
        val imported: Int,
        val duplicates: Int,
        val invalid: Int,
        val categoriesAdded: Int,
        val personsAdded: Int,
        val plansRestored: Int,
        val plansSkipped: Int
    )

    private fun readSnapshot(uri: Uri): ExportSnapshot {
        val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            ?: throw IOException("Не удалось открыть файл")
        if (bytes.isEmpty()) throw IOException("Файл пустой")
        try {
            return Json { ignoreUnknownKeys = true }
                .decodeFromString(ExportSnapshot.serializer(), bytes.decodeToString())
        } catch (e: SerializationException) {
            throw IOException("Файл не похож на резервную копию «Финансов» (JSON)")
        } catch (e: IllegalArgumentException) {
            throw IOException("Файл не похож на резервную копию «Финансов» (JSON)")
        }
    }

    private companion object {
        const val DEFAULT_COLOR = 0xFF546E7A.toInt()
        const val DEFAULT_EMOJI = "📦"
        const val DEFAULT_PERSON_EMOJI = "👤"
    }
}
