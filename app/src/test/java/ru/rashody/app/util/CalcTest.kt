package ru.rashody.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CalcTest {

    @Test
    fun plainNumber() {
        assertEquals(15000L, Calc.evalToKopecks("150"))
    }

    @Test
    fun addition() {
        assertEquals(35000L, Calc.evalToKopecks("150+200"))
    }

    @Test
    fun subtractionWithCommaDecimals() {
        assertEquals(74950L, Calc.evalToKopecks("1000-250,50"))
    }

    @Test
    fun dotEqualsComma() {
        assertEquals(74950L, Calc.evalToKopecks("1000-250.50"))
    }

    @Test
    fun spacesIgnored() {
        assertEquals(35000L, Calc.evalToKopecks(" 150 + 200 "))
    }

    @Test
    fun multiplicationHasPriority() {
        assertEquals(110_000L, Calc.evalToKopecks("100+5×200"))
    }

    @Test
    fun divisionHasPriority() {
        assertEquals(26_000L, Calc.evalToKopecks("1000÷5+2×30"))
    }

    @Test
    fun unaryMinus() {
        assertEquals(-5000L, Calc.evalToKopecks("−150+100"))
    }

    @Test
    fun unaryPlusAndMinusBetweenOperands() {
        assertEquals(5000L, Calc.evalToKopecks("150+-100"))
    }

    @Test
    fun negativeAndZeroResultsAreAllowedHere() {
        assertEquals(-5000L, Calc.evalToKopecks("50-100"))
        assertEquals(0L, Calc.evalToKopecks("100-100"))
    }

    @Test
    fun roundingHalfUpToKopeck() {
        assertEquals(3333L, Calc.evalToKopecks("100÷3"))
    }

    @Test
    fun unfinishedNumberAfterComma() {
        assertEquals(15000L, Calc.evalToKopecks("150,"))
    }

    @Test
    fun divisionByZero() {
        assertNull(Calc.evalToKopecks("100÷0"))
    }

    @Test
    fun incompleteExpression() {
        assertNull(Calc.evalToKopecks(""))
        assertNull(Calc.evalToKopecks("150+"))
        assertNull(Calc.evalToKopecks("150÷"))
    }

    @Test
    fun overLimitIsRejected() {
        // 1 000 000 001 ₽ — больше максимума в 1 000 000 000 ₽
        assertNull(Calc.evalToKopecks("1000000000+1"))
    }

    @Test
    fun overflowIsRejected() {
        assertNull(Calc.evalToKopecks("99999999999999999999999999×9"))
    }
}
