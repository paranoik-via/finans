package ru.rashody.app.data.xlsx

import android.content.Context
import android.net.Uri
import ru.rashody.app.data.db.entity.Person
import ru.rashody.app.data.repo.CategoryRepository
import ru.rashody.app.data.repo.ExpenseRepository
import ru.rashody.app.data.repo.PersonRepository
import ru.rashody.app.util.MoneyFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs

/** Итог импорта одного файла. */
data class ImportResult(
    val imported: Int,
    val duplicates: Int,
    val invalid: Int,
    val total: Int
)

/**
 * Импорт расходов из .xlsx и .xls (формат определяется по содержимому файла).
 * Столбцы ищутся по заголовкам первой строки
 * (дата, сумма, категория, заметка, кто — порядок любой). Категория подбирается
 * по имени среди существующих; незнакомая попадает в «Другое». Человек
 * («кто тратит») тоже подбирается по имени, незнакомый — создаётся.
 * Повторы пропускаются с учётом количества: строка, совпадающая с имеющимся
 * расходом (дата, сумма, категория, заметка, человек), не добавляется,
 * а одинаковые строки внутри одного файла — разные записи.
 */
class XlsxImporter(
    private val context: Context,
    private val expenseRepository: ExpenseRepository,
    private val categoryRepository: CategoryRepository,
    private val personRepository: PersonRepository
) {

    private val dateKeys = listOf("дата операции", "дата расхода", "дата", "date", "день", "когда")
    private val amountKeys = listOf(
        "сумма расхода", "сумма", "amount", "расход", "расходы", "стоимость", "цена", "price", "потрачено"
    )
    private val categoryKeys = listOf("категория расхода", "категория", "category", "статья расхода", "статья")
    private val noteKeys = listOf(
        "заметка", "комментарий", "описание", "note", "comment", "название", "операция", "товар"
    )
    private val personKeys = listOf("кто тратит", "кто", "человек", "для кого", "член семьи", "кому")

    private val dateFormatters = listOf(
        "d.M.yyyy", "d/M/yyyy", "yyyy-MM-dd", "d-M-yyyy",
        "d MMM yyyy", "d MMMM yyyy"
    ).map { DateTimeFormatter.ofPattern(it, Locale("ru")) } + listOf(
        "d MMM yyyy", "d MMMM yyyy", "MMM d yyyy"
    ).map { DateTimeFormatter.ofPattern(it, Locale.ENGLISH) }
    private val serialDate = Regex("\\d{5}(\\.\\d+)?")

    suspend fun import(uri: Uri): ImportResult = withContext(Dispatchers.IO) {
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("Не удалось открыть файл")
        val bytes = input.use { it.readBytes() }
        val rows = when {
            bytes.size >= 4 && bytes[0] == 'P'.code.toByte() && bytes[1] == 'K'.code.toByte() ->
                XlsxReader.parse(bytes.inputStream())
            bytes.size >= 8 && bytes[0] == 0xD0.toByte() && bytes[1] == 0xCF.toByte() &&
                bytes[2] == 0x11.toByte() && bytes[3] == 0xE0.toByte() ->
                XlsReader.parse(bytes)
            else -> throw IOException("Это не файл Excel: поддерживаются .xlsx и .xls")
        }
        if (rows.isEmpty()) throw IOException("Файл пустой")

        val header = rows.first().map { normalize(it) }
        val dateColumn = findColumn(header, dateKeys)
            ?: throw IOException("В первой строке не найден столбец с датой")
        val amountColumn = findColumn(header, amountKeys)
            ?: throw IOException("В первой строке не найден столбец с суммой")
        val categoryColumn = findColumn(header, categoryKeys)
        val noteColumn = findColumn(header, noteKeys)
        val personColumn = findColumn(header, personKeys)

        val zone = ZoneId.systemDefault()
        val categories = categoryRepository.getAll()
        val fallback = categories.firstOrNull { it.name.equals("Другое", ignoreCase = true) }
            ?: categories.firstOrNull()
        val personsByName = HashMap<String, Person>()
        personRepository.getAll().forEach { personsByName[it.name.lowercase()] = it }
        // Существующие расходы — с количеством одинаковых: три одинаковые
        // строки файла добавятся, только если таких в базе меньше трёх.
        // Так экспорт и повторный импорт не плодят повторов.
        val existing = HashMap<List<Any?>, Int>()
        expenseRepository.getAllSnapshot().forEach {
            val key = listOf(
                it.expense.date, it.expense.amount, it.expense.categoryId,
                it.expense.note.orEmpty(), it.expense.personId
            )
            existing[key] = (existing[key] ?: 0) + 1
        }

        var imported = 0
        var duplicates = 0
        var invalid = 0
        var total = 0

        rows.drop(1).forEach { row ->
            if (row.all { it.isNullOrBlank() }) return@forEach
            val dateText = row.getOrNull(dateColumn) ?: ""
            val amountText = row.getOrNull(amountColumn) ?: ""
            // Строка без даты и суммы — не расход (например, служебный столбец сбоку).
            if (dateText.isBlank() && amountText.isBlank()) return@forEach
            total++

            val date = parseDate(dateText)
            val kopecks = MoneyFormat.parseToKopecks(amountText)?.let(::abs)
            val name = categoryColumn?.let { row.getOrNull(it) }?.trim().orEmpty()
            val category = categories.firstOrNull { it.name.equals(name, ignoreCase = true) }
                ?: fallback
            val note = noteColumn?.let { row.getOrNull(it) }?.trim()?.ifEmpty { null }
            // «Кто тратит»: пустая ячейка — без отметки; незнакомое имя —
            // создаём человека, чтобы данные файла не терялись.
            val personName = personColumn?.let { row.getOrNull(it) }?.trim().orEmpty()
            val person = personName.takeIf { it.isNotEmpty() }?.let { who ->
                personsByName.getOrPut(who.lowercase()) {
                    Person(name = who, emoji = DEFAULT_PERSON_EMOJI)
                        .let { fresh -> fresh.copy(id = personRepository.add(fresh)) }
                }
            }

            if (date == null || kopecks == null || category == null) {
                invalid++
                return@forEach
            }

            val dateMillis = date.atStartOfDay(zone).toInstant().toEpochMilli()
            // Пустая заметка и у новых, и у сохранённых записей — пустая строка,
            // иначе повтор строки без заметки не распознается.
            // Повтор — строка, для которой в базе ещё есть несовпавшая такая же;
            // одинаковые строки файла — разные записи.
            val key = listOf<Any?>(dateMillis, kopecks, category.id, note.orEmpty(), person?.id)
            val have = existing[key] ?: 0
            if (have > 0) {
                existing[key] = have - 1
                duplicates++
            } else {
                expenseRepository.add(kopecks, category.id, dateMillis, note, person?.id)
                imported++
            }
        }
        ImportResult(imported, duplicates, invalid, total)
    }

    private fun findColumn(header: List<String>, keys: List<String>): Int? {
        val exact = header.indexOfFirst { cell -> keys.any { cell == it } }
        if (exact >= 0) return exact
        val partial = header.indexOfFirst { cell -> keys.any { cell.contains(it) } }
        return partial.takeIf { it >= 0 }
    }

    private fun normalize(text: String?): String =
        text.orEmpty().lowercase().replace('ё', 'е').replace("₽", "")
            .replace(Regex("\\s+"), " ").trim().trim(':', ',', ';')

    /** Дата в любом из привычных форматов либо порядковый номер дня Excel. */
    private fun parseDate(text: String): LocalDate? {
        val cleaned = text.trim().split(" ").first()
        if (cleaned.isEmpty()) return null
        for (formatter in dateFormatters) {
            try {
                return LocalDate.parse(cleaned, formatter)
            } catch (e: java.time.format.DateTimeParseException) {
                // пробуем следующий формат
            }
        }
        if (serialDate.matches(cleaned)) {
            val serial = cleaned.substringBefore('.').toLong()
            if (serial in 20000..80000) return LocalDate.of(1899, 12, 30).plusDays(serial)
        }
        return null
    }

    private companion object {
        const val DEFAULT_PERSON_EMOJI = "👤"
    }
}
