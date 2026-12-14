package ru.rashody.app.util

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

/**
 * Мини-калькулятор поля суммы: «150+200», «1000-250,50», «500×2».
 * Поддерживает + − × ÷ (и * /), приоритет умножения и деления,
 * унарный минус; запятая и точка равнозначны, пробелы игнорируются.
 */
object Calc {

    /** Как в [MoneyFormat]: суммы больше 1 000 000 000 ₽ не принимаем. */
    private const val MAX_KOPECKS = 100_000_000_000L

    private val HUNDRED = BigDecimal(100)

    /**
     * Вычисляет выражение в копейках или возвращает null, если оно
     * некорректно («150+», деление на ноль) или результат по модулю
     * больше максимума. Ноль и отрицательный результат возвращаются
     * как есть — поле суммы само решает, годится ли такая сумма.
     */
    fun evalToKopecks(expression: String): Long? {
        val value = eval(expression) ?: return null
        val kopecks = runCatching {
            value.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).longValueExact()
        }.getOrNull() ?: return null
        return if (kopecks in -MAX_KOPECKS..MAX_KOPECKS) kopecks else null
    }

    /** Вычисляет выражение в рублях (BigDecimal) или null, если оно некорректно. */
    fun eval(expression: String): BigDecimal? {
        val src = expression
            .filterNot { it.isWhitespace() }
            .replace(',', '.')
            .replace('×', '*')
            .replace('÷', '/')
            .replace('−', '-')
            .replace('–', '-')
        if (src.isEmpty()) return null
        val parser = Parser(src)
        val value = parser.parseExpression() ?: return null
        return if (parser.finished()) value else null
    }

    /**
     * Рекурсивный спуск: выражение — слагаемые через +/−,
     * слагаемое — множители через ×/÷, перед множителем может
     * стоять унарный минус.
     */
    private class Parser(private val src: String) {
        private var pos = 0

        fun finished(): Boolean = pos >= src.length

        fun parseExpression(): BigDecimal? {
            var left = parseTerm() ?: return null
            while (true) {
                val op = peekOperator() ?: return left
                if (op != '+' && op != '-') return left
                pos++
                val right = parseTerm() ?: return null
                left = if (op == '+') left.add(right) else left.subtract(right)
            }
        }

        private fun parseTerm(): BigDecimal? {
            var left = parseFactor() ?: return null
            while (true) {
                val op = peekOperator() ?: return left
                if (op != '*' && op != '/') return left
                pos++
                val right = parseFactor() ?: return null
                left = if (op == '*') {
                    left.multiply(right)
                } else {
                    runCatching { left.divide(right, MathContext.DECIMAL64) }.getOrNull()
                        ?: return null
                }
            }
        }

        private fun parseFactor(): BigDecimal? {
            val op = peekOperator()
            if (op == '-') {
                pos++
                return parseFactor()?.negate()
            }
            if (op == '+') {
                pos++
                return parseFactor()
            }
            return parseNumber()
        }

        private fun peekOperator(): Char? =
            if (pos < src.length && src[pos] in "+-*/") src[pos] else null

        /** Число: «150», «150,5», «,5», незавершённое «150,» тоже читается как 150. */
        private fun parseNumber(): BigDecimal? {
            val start = pos
            if (pos < src.length && src[pos] == '.') pos++
            while (pos < src.length && src[pos].isDigit()) pos++
            if (pos < src.length && src[pos] == '.' && pos > start) {
                pos++
                while (pos < src.length && src[pos].isDigit()) pos++
            }
            val text = src.substring(start, pos).trimEnd('.')
            if (text.isEmpty() || text == ".") return null
            return runCatching { BigDecimal(text) }.getOrNull()
        }
    }
}
