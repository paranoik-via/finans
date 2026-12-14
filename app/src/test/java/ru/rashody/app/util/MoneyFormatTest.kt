package ru.rashody.app.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyFormatTest {

    // formatRub

    @Test
    fun formatRub_zero() {
        assertEquals("0,00 ₽", MoneyFormat.formatRub(0))
    }

    @Test
    fun formatRub_simple() {
        assertEquals("123,45 ₽", MoneyFormat.formatRub(12345))
    }

    @Test
    fun formatRub_padsKopecks() {
        assertEquals("0,05 ₽", MoneyFormat.formatRub(5))
    }

    @Test
    fun formatRub_groupsThousands() {
        assertEquals("1 234 567,89 ₽", MoneyFormat.formatRub(123456789L))
    }

    @Test
    fun formatRub_negative() {
        assertEquals("-1,50 ₽", MoneyFormat.formatRub(-150))
    }

    @Test
    fun formatRub_wholeRubles() {
        assertEquals("1 500,00 ₽", MoneyFormat.formatRub(150000))
    }

    // formatPlain

    @Test
    fun formatPlain_wholeRubles() {
        assertEquals("1500", MoneyFormat.formatPlain(150000))
    }

    @Test
    fun formatPlain_withKopecks() {
        assertEquals("123,45", MoneyFormat.formatPlain(12345))
    }

    // parseToKopecks

    @Test
    fun parse_commaDecimal() {
        assertEquals(12345L, MoneyFormat.parseToKopecks("123,45"))
    }

    @Test
    fun parse_dotDecimal() {
        assertEquals(12345L, MoneyFormat.parseToKopecks("123.45"))
    }

    @Test
    fun parse_wholeNumber() {
        assertEquals(150000L, MoneyFormat.parseToKopecks("1500"))
    }

    @Test
    fun parse_oneDecimalDigit() {
        assertEquals(1230L, MoneyFormat.parseToKopecks("12,3"))
    }

    @Test
    fun parse_withSpaces() {
        assertEquals(999999L, MoneyFormat.parseToKopecks("9 999,99"))
    }

    @Test
    fun parse_rejectsGarbage() {
        assertNull(MoneyFormat.parseToKopecks("abc"))
        assertNull(MoneyFormat.parseToKopecks(""))
        assertNull(MoneyFormat.parseToKopecks("   "))
        assertNull(MoneyFormat.parseToKopecks("12,345"))
        assertNull(MoneyFormat.parseToKopecks("-5"))
        assertNull(MoneyFormat.parseToKopecks("1,2,3"))
    }

    @Test
    fun parse_rejectsZeroByDefault() {
        assertNull(MoneyFormat.parseToKopecks("0"))
        assertNull(MoneyFormat.parseToKopecks("0,00"))
    }

    @Test
    fun parse_allowsZeroWhenRequested() {
        assertEquals(0L, MoneyFormat.parseToKopecks("0", allowZero = true))
        assertEquals(0L, MoneyFormat.parseToKopecks("0,00", allowZero = true))
    }

    @Test
    fun parse_rejectsTooLarge() {
        assertNull(MoneyFormat.parseToKopecks("1000000001"))
    }

    @Test
    fun formatAndParseRoundTrip() {
        val original = 987654L
        assertEquals(original, MoneyFormat.parseToKopecks(MoneyFormat.formatPlain(original)))
    }
}
