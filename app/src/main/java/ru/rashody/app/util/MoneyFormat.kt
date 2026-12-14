package ru.rashody.app.util

/**
 * Работа с суммами. Все суммы хранятся в копейках (Long).
 */
object MoneyFormat {

    /** Верхняя граница вводимой суммы — 1 000 000 000 ₽. */
    private const val MAX_KOPECKS = 100_000_000_000L

    private val MONEY_REGEX = Regex("^\\d+([.,]\\d{1,2})?$")

    /** «1 234,56 ₽» — сумма с разделением разрядов и знаком минус. */
    fun formatRub(kopecks: Long): String {
        val negative = kopecks < 0
        val abs = if (negative) -kopecks else kopecks
        val rub = abs / 100
        val kop = (abs % 100).toString().padStart(2, '0')
        val sign = if (negative) "-" else ""
        return "$sign${groupThousands(rub)},$kop ₽"
    }

    /** «123,45» — без разделителей и валюты, для поля ввода. */
    fun formatPlain(kopecks: Long): String {
        val rub = kopecks / 100
        val kop = kopecks % 100
        return if (kop == 0L) rub.toString() else "$rub,${kop.toString().padStart(2, '0')}"
    }

    /**
     * Разбирает строку пользователя («1500», «1 500», «12,34», «12.5»)
     * в копейки. Возвращает null, если ввод некорректен, равен нулю
     * (кроме случая [allowZero], например для начального баланса)
     * или превышает максимум.
     */
    fun parseToKopecks(input: String, allowZero: Boolean = false): Long? {
        val cleaned = input
            .trim()
            .filterNot { it.isWhitespace() }
            .replace(',', '.')
        if (!MONEY_REGEX.matches(cleaned)) return null
        val parts = cleaned.split('.')
        val rub = parts[0].toLongOrNull() ?: return null
        val kop = if (parts.size == 2) {
            val kopText = if (parts[1].length == 1) parts[1] + "0" else parts[1]
            kopText.toIntOrNull() ?: return null
        } else {
            0
        }
        val total = rub * 100 + kop
        val min = if (allowZero) 0 else 1
        return if (total in min..MAX_KOPECKS) total else null
    }

    /** Вставляет пробелы между разрядами: 1234567 → «1 234 567». */
    private fun groupThousands(value: Long): String =
        value.toString().reversed().chunked(3).joinToString(" ").reversed()
}
