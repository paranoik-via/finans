package ru.rashody.app.data.xlsx

import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.util.zip.ZipInputStream

/**
 * Минимальное чтение первого листа .xlsx без сторонних библиотек:
 * файл — это zip с XML внутри, ячейки бывают числовыми, общими и встроенными строками.
 */
object XlsxReader {

    /** Читает первый лист: строки из ячеек, пустые ячейки — null. */
    fun parse(input: InputStream, newParser: () -> XmlPullParser = ::newParser): List<List<String?>> {
        var sheetXml: ByteArray? = null
        var sharedXml: ByteArray? = null
        ZipInputStream(input.buffered()).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                when {
                    entry.name == "xl/sharedStrings.xml" -> sharedXml = zip.readBytes()
                    sheetXml == null && entry.name.startsWith("xl/worksheets/sheet") &&
                        entry.name.endsWith(".xml") -> sheetXml = zip.readBytes()
                }
                zip.closeEntry()
            }
        }
        val sheet = sheetXml ?: throw IOException("В файле нет таблицы — похоже, это не .xlsx")
        val sharedStrings = sharedXml?.let { readSharedStrings(it, newParser) } ?: emptyList()
        return readSheet(sheet, sharedStrings, newParser)
    }

    /** Парсер без пространств имён: имена тегов читаются как есть. */
    private fun newParser(): XmlPullParser =
        XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }.newPullParser()

    private fun parser(xml: ByteArray, newParser: () -> XmlPullParser): XmlPullParser =
        newParser().apply { setInput(ByteArrayInputStream(xml), "UTF-8") }

    /** Текст общих строк: каждая внутри своего элемента si, текст — в элементах t. */
    private fun readSharedStrings(xml: ByteArray, newParser: () -> XmlPullParser): List<String> {
        val parser = parser(xml, newParser)
        val result = ArrayList<String>()
        val text = StringBuilder()
        var inItem = false
        var inText = false
        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "si" -> {
                        inItem = true
                        text.setLength(0)
                    }
                    "t" -> if (inItem) inText = true
                }
                XmlPullParser.TEXT -> if (inText) text.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "t" -> inText = false
                    "si" -> {
                        result.add(text.toString())
                        inItem = false
                    }
                }
                XmlPullParser.END_DOCUMENT -> return result
            }
        }
    }

    private fun readSheet(xml: ByteArray, sharedStrings: List<String>, newParser: () -> XmlPullParser): List<List<String?>> {
        val parser = parser(xml, newParser)
        val rows = ArrayList<List<String?>>()
        var cells: ArrayList<String?>? = null
        var nextColumn = 0
        var column = 0
        var cellType: String? = null
        var cellText = StringBuilder()
        var inCell = false
        var inValue = false

        fun put(list: ArrayList<String?>, index: Int, value: String) {
            while (list.size <= index) list.add(null)
            list[index] = value
        }

        while (true) {
            when (parser.next()) {
                XmlPullParser.START_TAG -> when (parser.name) {
                    "row" -> {
                        cells = ArrayList()
                        nextColumn = 0
                    }
                    "c" -> {
                        inCell = true
                        cellType = parser.getAttributeValue(null, "t")
                        cellText = StringBuilder()
                        val reference = parser.getAttributeValue(null, "r")
                        column = if (reference != null) columnIndex(reference) else nextColumn
                    }
                    "v", "t" -> if (inCell) inValue = true
                }
                XmlPullParser.TEXT -> if (inCell && inValue) cellText.append(parser.text)
                XmlPullParser.END_TAG -> when (parser.name) {
                    "v", "t" -> inValue = false
                    "c" -> {
                        cells?.let { list ->
                            val raw = cellText.toString()
                            val value = if (cellType == "s") {
                                sharedStrings.getOrNull(raw.trim().toIntOrNull() ?: -1)
                            } else {
                                raw
                            }
                            if (!value.isNullOrBlank()) put(list, column, value)
                        }
                        nextColumn = column + 1
                        inCell = false
                    }
                    "row" -> cells?.let { rows.add(it) }
                }
                XmlPullParser.END_DOCUMENT -> return rows
            }
        }
    }

    /** «B3» → 1 (столбцы с нуля). */
    private fun columnIndex(reference: String): Int {
        var index = 0
        for (char in reference) {
            if (!char.isLetter()) break
            index = index * 26 + (char.uppercaseChar() - 'A' + 1)
        }
        return index - 1
    }
}
