package ru.rashody.app.data.xlsx

import java.io.ByteArrayOutputStream
import java.math.BigDecimal
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Ячейка листа: текст, число или дата. */
sealed class XlsxCell {
    data class Text(val value: String) : XlsxCell()
    data class Number(val value: Double) : XlsxCell()
    data class Date(val value: LocalDate) : XlsxCell()
}

/**
 * Минимальная запись .xlsx без сторонних библиотек — в пару к [XlsxReader]:
 * файл — zip с XML внутри (типы содержимого, связи, книга, стили, лист и
 * таблица общих строк). Один лист, текстовые, числовые ячейки и даты.
 */
object XlsxWriter {

    private const val XML_HEAD = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"

    // Стили ячеек (таблица cellXfs): 0 — обычная, 1 — заголовок, 2 — дата.
    private const val HEADER_STYLE = 1
    private const val DATE_STYLE = 2

    /** Предел текста в одной ячейке Excel. */
    private const val MAX_TEXT_LENGTH = 32767

    /** Начало отсчёта дат Excel (система 1900, с её счётом високосного 1900 года). */
    private val EXCEL_EPOCH: LocalDate = LocalDate.of(1899, 12, 30)

    /**
     * Собирает файл с листом [sheetName] и ячейками [cells] (строка — список ячеек,
     * пустые — null); первая строка считается заголовком и пишется жирным.
     * [columnWidths] — ширины столбцов в символах.
     */
    fun write(sheetName: String, cells: List<List<XlsxCell?>>, columnWidths: IntArray = intArrayOf()): ByteArray {
        // Тексты идут в таблицу общих строк, ячейка хранит номер в ней.
        val strings = LinkedHashMap<String, Int>()
        var textCells = 0
        var lastRow = -1
        var lastColumn = -1
        val rows = StringBuilder()
        cells.forEachIndexed { index, line ->
            val content = ArrayList<String>()
            line.forEachIndexed { column, cell ->
                val reference = "\"${columnLetter(column)}${index + 1}\""
                val text = (cell as? XlsxCell.Text)?.let { xml(it.value).take(MAX_TEXT_LENGTH) } ?: ""
                when {
                    cell is XlsxCell.Text && text.isNotEmpty() -> {
                        // Жирным выделена только первая строка — заголовок.
                        val style = if (index == 0) HEADER_STYLE else 0
                        content += "<c r=$reference s=\"$style\" t=\"s\"><v>${strings.getOrPut(text) { strings.size }}</v></c>"
                        textCells++
                    }
                    cell is XlsxCell.Number -> content +=
                        "<c r=$reference><v>${BigDecimal.valueOf(cell.value).stripTrailingZeros().toPlainString()}</v></c>"
                    cell is XlsxCell.Date -> content +=
                        "<c r=$reference s=\"$DATE_STYLE\"><v>${ChronoUnit.DAYS.between(EXCEL_EPOCH, cell.value)}</v></c>"
                }
            }
            if (content.isNotEmpty()) {
                lastRow = index
                lastColumn = line.indexOfLast { it != null }
                rows.append("<row r=\"${index + 1}\">").append(content.joinToString("")).append("</row>")
            }
        }

        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun entry(name: String, part: String) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(part.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
            entry("[Content_Types].xml", CONTENT_TYPES)
            entry("_rels/.rels", XML_HEAD +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
                "</Relationships>")
            entry("xl/workbook.xml", XML_HEAD +
                "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
                "<sheets><sheet name=\"${xml(sheetName, attribute = true)}\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
                "</workbook>")
            entry("xl/_rels/workbook.xml.rels", XML_HEAD +
                "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
                "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
                "<Relationship Id=\"rId3\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/sharedStrings\" Target=\"sharedStrings.xml\"/>" +
                "</Relationships>")
            entry("xl/styles.xml", STYLES)
            entry("xl/worksheets/sheet1.xml", XML_HEAD +
                "<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
                "<dimension ref=\"A1:${columnLetter(maxOf(lastColumn, 0))}${lastRow + 1}\"/>" +
                "<cols>" + columnWidths.indices.joinToString("") { column ->
                    "<col min=\"${column + 1}\" max=\"${column + 1}\" width=\"${columnWidths[column]}\" customWidth=\"1\"/>"
                } + "</cols>" +
                "<sheetData>$rows</sheetData>" +
                "</worksheet>")
            entry("xl/sharedStrings.xml", XML_HEAD +
                "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" " +
                "count=\"$textCells\" uniqueCount=\"${strings.size}\">" +
                strings.keys.joinToString("") { "<si><t xml:space=\"preserve\">$it</t></si>" } +
                "</sst>")
        }
        return out.toByteArray()
    }

    private const val CONTENT_TYPES = XML_HEAD +
        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
        "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
        "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
        "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
        "<Override PartName=\"/xl/sharedStrings.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sharedStrings+xml\"/>" +
        "</Types>"

    /**
     * Стили: формат даты ДД.ММ.ГГГГ (точки экранированы — вид не зависит от
     * региональных настроек Excel), обычный и жирный Calibri 11 и три стиля ячеек.
     */
    private const val STYLES = XML_HEAD +
        "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
        "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"DD\\.MM\\.YYYY\"/></numFmts>" +
        "<fonts count=\"2\">" +
        "<font><sz val=\"11\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
        "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
        "</fonts>" +
        // Excel требует минимум две заливки: пустую и серую.
        "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill>" +
        "<fill><patternFill patternType=\"gray125\"/></fill></fills>" +
        "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
        "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
        "<cellXfs count=\"3\">" +
        "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
        "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
        "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
        "</cellXfs>" +
        "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
        "<dxfs count=\"0\"/>" +
        "<tableStyles count=\"0\" defaultTableStyle=\"TableStyleMedium2\" defaultPivotStyle=\"PivotStyleLight16\"/>" +
        "</styleSheet>"

    /** 0 → «A», 26 → «AA». */
    private fun columnLetter(index: Int): String {
        val letters = StringBuilder()
        var value = index
        while (value >= 0) {
            letters.append('A' + value % 26)
            value = value / 26 - 1
        }
        return letters.reverse().toString()
    }

    /** Текст для XML: без символов, недопустимых в XML 1.0 (иначе файл не откроется), со спецсимволами. */
    private fun xml(value: String, attribute: Boolean = false): String = buildString(value.length) {
        for (char in value) {
            when {
                char == '&' -> append("&amp;")
                char == '<' -> append("&lt;")
                char == '>' -> append("&gt;")
                attribute && char == '"' -> append("&quot;")
                char.code >= 0x20 || char == '\t' || char == '\n' || char == '\r' -> append(char)
            }
        }
    }
}
