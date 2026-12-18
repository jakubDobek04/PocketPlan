package com.example.pocketplan

import com.example.pocketplan.ui.filterReminderTimeInput
import com.example.pocketplan.ui.parseReminderTime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReminderTimeInputTest {

    @Test
    fun parsesValidTimes() {
        assertEquals(20 to 30, parseReminderTime("20:30"))
        assertEquals(7 to 5, parseReminderTime("7:05"))
        assertEquals(0 to 0, parseReminderTime("00:00"))
        assertEquals(23 to 59, parseReminderTime("23.59"))
        assertEquals(18 to 45, parseReminderTime("1845"))
    }

    @Test
    fun rejectsInvalidTimes() {
        assertNull(parseReminderTime(""))
        assertNull(parseReminderTime("24:00"))
        assertNull(parseReminderTime("12:60"))
        assertNull(parseReminderTime("12:5"))
        assertNull(parseReminderTime("ab:cd"))
    }

    @Test
    fun filtersInput() {
        assertEquals("20:30", filterReminderTimeInput("20:30abc"))
        assertEquals("20:30", filterReminderTimeInput("20.30"))
        assertEquals("12:34", filterReminderTimeInput("12:345"))
    }
}
