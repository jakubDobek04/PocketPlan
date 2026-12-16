package com.example.pocketplan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TransactionDatesTest {

    @Test
    fun monthKey_parsesStoredDate() {
        assertEquals("2026-12", TransactionDates.monthKey("09.12.2026"))
        assertEquals("2025-01", TransactionDates.monthKey(" 31.01.2025 "))
    }

    @Test
    fun monthKey_returnsNullForInvalidDate() {
        assertNull(TransactionDates.monthKey(""))
        assertNull(TransactionDates.monthKey(null))
        assertNull(TransactionDates.monthKey("2026-12-09"))
    }

    @Test
    fun sortKey_ordersChronologically() {
        assertTrue(TransactionDates.sortKey("01.01.2027") > TransactionDates.sortKey("31.12.2026"))
        assertTrue(TransactionDates.sortKey("10.12.2026") > TransactionDates.sortKey("09.12.2026"))
        assertEquals(0, TransactionDates.sortKey("zła data"))
    }

    @Test
    fun monthSummary_matchesProjectExample() {
        // Przykład z założeń projektu: limit 1500 zł, wydatki 900 zł → 60%, zostaje 600 zł.
        val summary = MonthSummary(spent = 900.0, income = 0.0, limit = 1500.0, totalBalance = -900.0)
        assertEquals(60f, summary.usedPercent, 0.001f)
        assertEquals(600.0, summary.remaining, 0.001)
        assertEquals(0.0, summary.overrun, 0.001)
    }
}
