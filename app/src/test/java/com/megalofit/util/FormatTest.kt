package com.megalofit.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class FormatTest {
    @Test
    fun formatsKgWithoutTrailingZeroAndWithComma() {
        assertEquals("40", formatKg(40.0))
        assertEquals("42,5", formatKg(42.5))
        assertEquals("1234,6", formatKg(1234.56))
    }

    @Test
    fun parsesKgWithCommaOrDot() {
        assertEquals(42.5, parseKg("42,5")!!, 0.0)
        assertEquals(42.5, parseKg(" 42.5 ")!!, 0.0)
        assertNull(parseKg("abc"))
        assertNull(parseKg("-5"))
    }

    @Test
    fun weekStartsOnMonday() {
        // 3 dic 2026 es jueves → lunes 30 nov.
        val expected = LocalDate.of(2026, 11, 30).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(expected, startOfWeekMillis(LocalDate.of(2026, 12, 3), ZoneOffset.UTC))
    }
}
