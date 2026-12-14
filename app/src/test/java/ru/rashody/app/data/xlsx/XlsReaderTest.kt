package ru.rashody.app.data.xlsx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import java.io.File

class XlsReaderTest {

    /**
     * Образец, созданный настоящим Excel (sample/make_xls.ps1): даты, числа
     * с копейками, формулы, длинный текст и таблица строк длиннее одной записи.
     */
    private fun sample(name: String): ByteArray {
        val file = File("src/test/resources/$name")
        assumeTrue("нет образца $name", file.exists())
        return file.readBytes()
    }

    @Test
    fun readsHeader_dates_numbers_formulas_andLongStrings() {
        val rows = XlsReader.parse(sample("import_sample.xls"))

        fun cells(row: Int): List<String?> {
            val values = rows[row]
            return values.take(4) + List(4 - minOf(4, values.size)) { null }
        }

        assertEquals(listOf("Дата", "Категория", "Сумма", "Заметка"), cells(0))
        assertEquals(listOf("46362", "Кафе", "420", "Обед"), cells(1))
        assertEquals(listOf("46359", "Транспорт", "32.5", "Такси"), cells(2))
        assertEquals(listOf("46358", "Продукты", "1234.56", null), cells(3))
        assertEquals(listOf("46357", "Здоровье", "550", "Витамины"), cells(4))
        assertEquals(listOf("46363", "Кафе", "99.99", "Кофе с собой"), cells(5))
        assertEquals(601, rows.size)
        assertTrue((rows[600][5] as String).startsWith("Служебная строка номер 600"))
    }

    @Test
    fun truncatedFile_throwsInsteadOfHanging() {
        val full = sample("import_sample.xls")
        for (size in listOf(4, 512, 600, 2000, 40000)) {
            val result = runCatching { XlsReader.parse(full.copyOf(size)) }
            assertTrue("размер $size: ${result.exceptionOrNull()}", result.isFailure || result.getOrThrow().isEmpty())
        }
    }
}
