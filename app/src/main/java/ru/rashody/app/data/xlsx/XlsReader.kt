package ru.rashody.app.data.xlsx

import java.io.IOException
import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Минимальное чтение первого листа двоичного .xls (Excel 97–2003, BIFF8)
 * без сторонних библиотек. Файл — контейнер OLE2 с потоком «Workbook»
 * из записей BIFF; нужны лишь строки таблицы, числа и текст.
 */
object XlsReader {

    private const val END_OF_CHAIN: Int = -2 // 0xFFFFFFFE
    private const val FREE_SECTOR: Int = -1 // 0xFFFFFFFF

    // Идентификаторы записей BIFF.
    private const val BOF = 0x0809
    private const val EOF = 0x000A
    private const val FILE_PASS = 0x002F
    private const val FORMULA = 0x0006
    private const val STRING = 0x0207
    private const val NUMBER = 0x0203
    private const val LABEL = 0x0204
    private const val RK = 0x027E
    private const val SST = 0x00FC
    private const val LABEL_SST = 0x00FD
    private const val MUL_RK = 0x00BD
    private const val CONTINUE = 0x003C

    /** Читает первый лист: строки из ячеек, пустые ячейки — null. */
    fun parse(bytes: ByteArray): List<List<String?>> {
        val workbook = OleContainer(bytes).openWorkbook()
        return readWorkbook(workbook)
    }

    // ---- Записи BIFF ----

    private fun readWorkbook(stream: ByteArray): List<List<String?>> {
        val rows = ArrayList<ArrayList<String?>>()
        val sharedStrings = ArrayList<String>()
        // Ячейка формулы с текстовым результатом: текст идёт следующей записью STRING.
        var pendingStringCell: Pair<Int, Int>? = null

        var pos = 0
        var firstRecord = true
        while (pos + 4 <= stream.size) {
            val id = uShort(stream, pos)
            val length = uShort(stream, pos + 2)
            val data = pos + 4
            val end = data + length
            if (end > stream.size) break
            var resumeAt = end

            when (id) {
                BOF -> if (firstRecord) {
                    firstRecord = false
                    if (uShort(stream, data) != 0x0600) {
                        throw IOException("Формат Excel 95 не поддерживается — сохраните файл как Excel 97–2003 (.xls)")
                    }
                }
                FILE_PASS -> throw IOException("Файл защищён паролем")
                SST -> {
                    val (parts, continuationEnd) = joinContinuations(stream, data, end)
                    resumeAt = continuationEnd
                    val cursor = Segments(parts)
                    val total = cursor.int() // общее число ссылок на строки — не нужно
                    val unique = cursor.int()
                    repeat(unique) { sharedStrings.add(readString(cursor)) }
                }
                LABEL_SST -> {
                    val row = uShort(stream, data)
                    val column = uShort(stream, data + 2)
                    val index = int(stream, data + 6)
                    put(rows, row, column, sharedStrings.getOrNull(index))
                }
                LABEL -> {
                    val row = uShort(stream, data)
                    val column = uShort(stream, data + 2)
                    val cursor = Segments(listOf(Slice(stream, data + 6, end)))
                    put(rows, row, column, readString(cursor))
                }
                NUMBER -> putNumber(
                    rows, stream, uShort(stream, data), uShort(stream, data + 2), data + 6
                )
                RK -> {
                    val row = uShort(stream, data)
                    val column = uShort(stream, data + 2)
                    put(rows, row, column, format(rkValue(int(stream, data + 6))))
                }
                MUL_RK -> {
                    val row = uShort(stream, data)
                    val firstColumn = uShort(stream, data + 2)
                    val lastColumn = uShort(stream, end - 2)
                    for (column in firstColumn..lastColumn) {
                        val offset = data + 4 + (column - firstColumn) * 6
                        put(rows, row, column, format(rkValue(int(stream, offset + 2))))
                    }
                }
                FORMULA -> {
                    val row = uShort(stream, data)
                    val column = uShort(stream, data + 2)
                    val result = readFormulaResult(stream, data + 6)
                    if (result != null) put(rows, row, column, result) else pendingStringCell = row to column
                }
                STRING -> pendingStringCell?.let { (row, column) ->
                    val cursor = Segments(listOf(Slice(stream, data, end)))
                    put(rows, row, column, readString(cursor))
                    pendingStringCell = null
                }
                EOF -> Unit
            }
            pos = resumeAt
        }
        return rows
    }

    /** [SST] и следующие за ним [CONTINUE] — одна логическая запись; возвращает её части и конец. */
    private fun joinContinuations(stream: ByteArray, data: Int, end: Int): Pair<List<Slice>, Int> {
        val parts = ArrayList<Slice>()
        parts.add(Slice(stream, data, end))
        var next = end
        while (next + 4 <= stream.size && uShort(stream, next) == CONTINUE) {
            val length = uShort(stream, next + 2)
            parts.add(Slice(stream, next + 4, next + 4 + length))
            next += 4 + length
        }
        return parts to next
    }

    /** Результат формулы: число либо признак текста, который придёт записью STRING. */
    private fun readFormulaResult(stream: ByteArray, offset: Int): String? {
        val low = int(stream, offset).toLong() and 0xFFFFFFFFL
        val high = int(stream, offset + 4)
        if (high ushr 16 == 0xFFFF) return null // строка, логическое значение, ошибка или пусто
        return if ((high.toLong() and 0xC0000000L) == 0L && low == 0L) {
            // Целое число хранится в старшем слове со сдвигом на один бит.
            ((high shl 1) shr 1).toString()
        } else {
            format(Double.fromBits((high.toLong() shl 32) or low))
        }
    }

    // ---- Строки BIFF8 ----

    private class Slice(val bytes: ByteArray, val start: Int, val end: Int)
    private class Segments(parts: List<Slice>) {
        private val slices = parts
        private val starts = LongArray(parts.size)   // начало каждой части в общем потоке
        private var base = 0L
        val total: Long
        var pos = 0L

        init {
            for (i in parts.indices) {
                starts[i] = base
                base += parts[i].end - parts[i].start
            }
            total = base
        }

        private fun index(): Int {
            var i = slices.size - 1
            while (i > 0 && starts[i] > pos) i--
            return i
        }

        fun byte(): Int {
            val i = index()
            val slice = slices[i]
            val value = slice.bytes[slice.start + (pos - starts[i]).toInt()].toInt() and 0xFF
            pos++
            return value
        }

        fun short(): Int = byte() or (byte() shl 8)
        fun int(): Int = short() or (short() shl 16)

        fun skip(count: Long) { pos += count }

        /** Курсор стоит в начале очередной части — дальше идёт байт флага кодировки. */
        fun atBoundary(): Boolean {
            val i = index()
            return i > 0 && pos == starts[i]
        }

        fun untilBoundary(): Long {
            val i = index()
            val slice = slices[i]
            return slice.end - slice.start - (pos - starts[i])
        }
    }

    /** Строка BIFF8: длина, флаги, текст (возможно, через CONTINUE), обогащённые выноски. */
    private fun readString(cursor: Segments): String {
        val length = cursor.short()
        val flags = cursor.byte()
        val runCount = if (flags and 0x08 != 0) cursor.short() else 0
        val extLength = if (flags and 0x10 != 0) cursor.int() else 0

        var wide = flags and 0x01 != 0
        var highByte = if (flags and 0x80 != 0) 0x0100 else 0
        val text = StringBuilder(length)
        var remaining = length
        while (remaining > 0) {
            if (cursor.atBoundary()) {
                val next = cursor.byte()
                wide = next and 0x01 != 0
                highByte = if (next and 0x80 != 0) 0x0100 else 0
            }
            val available = cursor.untilBoundary()
            if (wide) {
                val count = minOf(remaining.toLong(), available / 2).toInt()
                if (count == 0) break
                repeat(count) { text.append(cursor.short().toChar()) }
                remaining -= count
            } else {
                val count = minOf(remaining.toLong(), available).toInt()
                if (count == 0) break
                repeat(count) { text.append((cursor.byte() or highByte).toChar()) }
                remaining -= count
            }
        }
        return text.toString()
    }

    // ---- Числа ----

    /**
     * RK: либо целое 30 бит (бит 1), либо старшие биты числа double;
     * бит 0 — значение поделено на 100.
     */
    private fun rkValue(rk: Int): Double {
        val value = if (rk and 2 != 0) {
            (rk shr 2).toDouble()
        } else {
            Double.fromBits((rk.toLong() and 0xFFFFFFFCL) shl 32)
        }
        return if (rk and 1 != 0) value / 100 else value
    }

    /** «1200», «350.5»: без хвоста погрешности двоичной арифметики. */
    private fun format(value: Double): String =
        if (value.isNaN() || value.isInfinite()) "" else BigDecimal(value)
            .setScale(6, RoundingMode.HALF_UP).stripTrailingZeros().toPlainString()

    private fun putNumber(
        rows: ArrayList<ArrayList<String?>>, stream: ByteArray, row: Int, column: Int, offset: Int
    ) {
        val bits = (int(stream, offset + 4).toLong() shl 32) or (int(stream, offset).toLong() and 0xFFFFFFFFL)
        put(rows, row, column, format(Double.fromBits(bits)))
    }

    private fun put(rows: ArrayList<ArrayList<String?>>, row: Int, column: Int, value: String?) {
        if (row < 0 || column < 0 || row > 1_048_576 || column > 16_384) return
        while (rows.size <= row) rows.add(ArrayList())
        val cells = rows[row]
        while (cells.size <= column) cells.add(null)
        if (!value.isNullOrBlank()) cells[column] = value
    }

    private fun uShort(bytes: ByteArray, index: Int): Int =
        (bytes[index].toInt() and 0xFF) or ((bytes[index + 1].toInt() and 0xFF) shl 8)

    private fun int(bytes: ByteArray, index: Int): Int = uShort(bytes, index) or (uShort(bytes, index + 2) shl 16)

    // ---- Контейнер OLE2 ----

    /** Оглавление и таблицы размещения секторов контейнера OLE2. */
    private class OleContainer(private val bytes: ByteArray) {
        private val sectorSize = 1 shl uShort(bytes, 30)
        private val cutoff = int(bytes, 56)
        // Заголовок занимает 512 байт; при секторах крупнее он сам занимает целый сектор.
        private val headerSize = if (sectorSize == 512) 512 else sectorSize
        private val fatList = ArrayList<Int>()
        private var miniStream = ByteArray(0)
        private val miniFat = ArrayList<Int>()

        init {
            if (bytes.size < 512 || int(bytes, 0) != 0xE011CFD0.toInt()) {
                throw IOException("Файл повреждён: не удалось прочитать контейнер .xls")
            }
            for (i in 0 until 109) {
                val id = int(bytes, 76 + i * 4)
                if (id != FREE_SECTOR) readFatSector(id)
            }
            // Таблица FAT длиннее 109 секторов продолжается цепочкой DIFAT.
            var difat = int(bytes, 68)
            var guard = 0
            while (difat != END_OF_CHAIN && difat != FREE_SECTOR && guard++ < 10_000) {
                val sector = sector(difat)
                val entries = sectorSize / 4 - 1
                for (i in 0 until entries) {
                    val id = int(sector, i * 4)
                    if (id != FREE_SECTOR) readFatSector(id)
                }
                difat = int(sector, entries * 4)
            }

            val directory = readChain(int(bytes, 48))
            if (directory.isEmpty()) throw IOException("Файл повреждён: нет оглавления")
            val root = int(directory, 116)
            miniStream = readChain(root)
            var mini = int(bytes, 60)
            guard = 0
            while (mini != END_OF_CHAIN && mini != FREE_SECTOR && guard++ < 1_000_000) {
                val sector = sector(mini)
                for (i in 0 until sectorSize / 4) miniFat.add(int(sector, i * 4))
                mini = next(mini)
            }
        }

        private fun sector(id: Int): ByteArray {
            val start = headerSize + id * sectorSize
            if (start < 0 || start + sectorSize > bytes.size) return ByteArray(sectorSize)
            return bytes.copyOfRange(start, start + sectorSize)
        }

        private fun readFatSector(id: Int) {
            if (id < 0) return
            val sector = sector(id)
            for (i in 0 until sectorSize / 4) fatList.add(int(sector, i * 4))
        }

        private fun next(id: Int): Int = fatList.getOrNull(id) ?: END_OF_CHAIN

        private fun readChain(start: Int): ByteArray {
            val out = java.io.ByteArrayOutputStream()
            var id = start
            var guard = 0
            while (id != END_OF_CHAIN && id != FREE_SECTOR && guard++ < 1_000_000) {
                out.write(sector(id))
                id = next(id)
            }
            return out.toByteArray()
        }

        private fun readMiniChain(start: Int, size: Int): ByteArray {
            val out = ByteArray(size)
            var id = start
            var offset = 0
            var guard = 0
            while (id != END_OF_CHAIN && id != FREE_SECTOR && offset < size && guard++ < 1_000_000) {
                val from = id * 64
                val count = minOf(64, size - offset)
                if (from + count <= miniStream.size) {
                    miniStream.copyInto(out, offset, from, from + count)
                }
                offset += count
                id = miniFat.getOrNull(id) ?: END_OF_CHAIN
            }
            return out
        }

        /** Поток «Workbook» (или «Book» в старых файлах). */
        fun openWorkbook(): ByteArray {
            val directory = readChain(int(bytes, 48))
            for (at in directory.indices step 128) {
                if (at + 128 > directory.size) break
                val type = directory[at + 66].toInt() and 0xFF
                if (type == 0 || type == 5) continue
                val nameLength = uShort(directory, at + 64) / 2 - 1
                if (nameLength <= 0) continue
                val name = String(directory, at + 0, nameLength * 2, Charsets.UTF_16LE)
                if (!name.equals("Workbook", ignoreCase = true) && !name.equals("Book", ignoreCase = true)) continue
                val size = int(directory, at + 120)
                val start = int(directory, at + 116)
                return if (size < cutoff) readMiniChain(start, size) else readChain(start).copyOf(size)
            }
            throw IOException("В файле нет таблицы — похоже, это не .xls")
        }
    }
}
