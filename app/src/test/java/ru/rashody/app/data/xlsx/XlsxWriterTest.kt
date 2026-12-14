package ru.rashody.app.data.xlsx

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.kxml2.io.KXmlParser
import java.io.ByteArrayInputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** Записанный [XlsxWriter] файл читается обратно собственным [XlsxReader]. */
class XlsxWriterTest {

    private val header = listOf("Дата", "Сумма", "Категория", "Заметка").map { XlsxCell.Text(it) }
    private val widths = intArrayOf(12, 14, 20, 40)

    private fun row(date: LocalDate, amount: Double, category: String?, note: String?) = listOf(
        XlsxCell.Date(date),
        XlsxCell.Number(amount),
        category?.let { XlsxCell.Text(it) },
        note?.let { XlsxCell.Text(it) }
    )

    /** Как читатель видит дату — порядковый номер дня Excel. */
    private fun serial(date: LocalDate): String =
        ChronoUnit.DAYS.between(LocalDate.of(1899, 12, 30), date).toString()

    /** Файл, прочитанный собственным читателем (парсер — настоящий, из kxml2). */
    private fun roundTrip(vararg rows: List<XlsxCell?>): List<List<String?>> {
        val file = XlsxWriter.write("Расходы", listOf(header) + rows, widths)
        assertEquals("Сигнатура zip", "PK", file.take(2).joinToString("") { (it.toInt() and 0xFF).toChar().toString() })
        return XlsxReader.parse(ByteArrayInputStream(file)) { KXmlParser() }
    }

    /** Дополняет строку пустыми ячейками до четырёх столбцов. */
    private fun List<String?>.padded(): List<String?> = this + List(4 - minOf(4, size)) { null }

    @Test
    fun text_numbers_dates_andGaps() {
        val rows = roundTrip(
            row(LocalDate.of(2026, 12, 6), 1234.56, "Продукты", "Хлеб"),
            row(LocalDate.of(2026, 11, 30), 32.5, "Транспорт", null),
            row(LocalDate.of(2026, 1, 1), 420.0, "Кафе и рестораны", "Обед; ёжик, ünïcödé, 日本語 🍏")
        )
        assertEquals(4, rows.size)
        assertEquals(listOf("Дата", "Сумма", "Категория", "Заметка"), rows[0].padded())
        assertEquals(listOf("46362", "1234.56", "Продукты", "Хлеб"), rows[1].padded())
        assertEquals(listOf(serial(LocalDate.of(2026, 11, 30)), "32.5", "Транспорт", null), rows[2].padded())
        assertEquals(
            listOf(serial(LocalDate.of(2026, 1, 1)), "420", "Кафе и рестораны", "Обед; ёжик, ünïcödé, 日本語 🍏"),
            rows[3].padded()
        )
    }

    @Test
    fun headerOnly_noRows() {
        assertEquals(listOf(listOf("Дата", "Сумма", "Категория", "Заметка")), roundTrip())
    }

    @Test
    fun manyRows_repeatedTextsAndBigNumbers() {
        val many = (1..400).map { day ->
            row(LocalDate.of(2026, 1, 1).plusDays(day.toLong()), day / 100.0, "Категория ${day % 7}", "Заметка номер $day")
        }
        val rows = roundTrip(*many.toTypedArray())
        assertEquals(401, rows.size)
        fun expected(index: Int) = listOf(
            serial(LocalDate.of(2026, 1, 1).plusDays(index.toLong())),
            BigDecimal.valueOf(index / 100.0).stripTrailingZeros().toPlainString(),
            "Категория ${index % 7}",
            "Заметка номер $index"
        )
        assertEquals(expected(1).padded(), rows[1].padded())
        assertEquals(expected(100).padded(), rows[100].padded())
        assertEquals(expected(400).padded(), rows[400].padded())
    }

    @Test
    fun bigNumber_hasNoExponent() {
        val rows = roundTrip(row(LocalDate.of(2026, 1, 1), 1.0E9, null, null))
        assertEquals(listOf("46023", "1000000000", null, null), rows[1].padded())
    }

    @Test
    fun specialCharacters_areEscaped_andInvalidOnesDropped() {
        val text = "<b> & \"кавычки\" 'апостроф'</b>\tтабуляция\u0001конец\u0000"
        val rows = roundTrip(row(LocalDate.of(2026, 5, 9), 9.99, "Другое", text))
        assertEquals("<b> & \"кавычки\" 'апостроф'</b>\tтабуляцияконец", rows[1][3])
    }

    @Test
    fun leadingAndTrailingSpaces_areKept() {
        val rows = roundTrip(row(LocalDate.of(2026, 5, 9), 9.99, "  категория с пробелами  ", " заметка "))
        assertEquals("  категория с пробелами  ", rows[1][2])
        assertEquals(" заметка ", rows[1][3])
    }

    /** Текст длиннее предела Excel обрезается, файл остаётся читаемым. */
    @Test
    fun textOverExcelLimit_isCut() {
        val rows = roundTrip(row(LocalDate.of(2026, 5, 9), 1.0, null, "я".repeat(40000)))
        assertEquals(32767, rows[1][3]!!.length)
    }

    /** Столбцы за «Z» и строки с пропусками. */
    @Test
    fun farColumns_andSparseRows() {
        val sparse = List(30) { emptyList<XlsxCell?>() } + listOf(
            List(27) { null } + listOf(XlsxCell.Text("за Z"), XlsxCell.Number(7.5))
        )
        val rows = roundTrip(*sparse.toTypedArray())
        assertEquals(2, rows.size)
        assertTrue(rows[1].size >= 29)
        assertEquals("за Z", rows[1][27])
        assertEquals("7.5", rows[1][28])
    }
}
