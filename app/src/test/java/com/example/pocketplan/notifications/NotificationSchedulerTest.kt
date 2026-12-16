package com.example.pocketplan.notifications

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Calendar

class NotificationSchedulerTest {

    private fun calendarAt(hour: Int, minute: Int): Calendar = Calendar.getInstance().apply {
        set(2026, Calendar.NOVEMBER, 26, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }

    @Test
    fun `before reminder time returns same day delay`() {
        val now = calendarAt(15, 0)
        val target = calendarAt(20, 0)

        val delay = NotificationScheduler.millisUntilNextReminder(now)

        assertEquals(target.timeInMillis - now.timeInMillis, delay)
    }

    @Test
    fun `after reminder time returns next day`() {
        val now = calendarAt(21, 0)
        val target = calendarAt(20, 0).apply { add(Calendar.DAY_OF_YEAR, 1) }

        val delay = NotificationScheduler.millisUntilNextReminder(now)

        assertEquals(target.timeInMillis - now.timeInMillis, delay)
    }

    @Test
    fun `exactly at reminder time returns next day`() {
        val now = calendarAt(20, 0)
        val target = calendarAt(20, 0).apply { add(Calendar.DAY_OF_YEAR, 1) }

        val delay = NotificationScheduler.millisUntilNextReminder(now)

        assertEquals(target.timeInMillis - now.timeInMillis, delay)
    }

    @Test
    fun `custom hour and minute are used`() {
        val now = calendarAt(9, 15)
        val target = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 45)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, 1)
        }

        val delay = NotificationScheduler.millisUntilNextReminder(now, hour = 7, minute = 45)

        assertEquals(target.timeInMillis - now.timeInMillis, delay)
    }

    @Test
    fun `custom time later today returns same day delay`() {
        val now = calendarAt(7, 30)
        val target = Calendar.getInstance().apply {
            timeInMillis = now.timeInMillis
            set(Calendar.HOUR_OF_DAY, 7)
            set(Calendar.MINUTE, 45)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val delay = NotificationScheduler.millisUntilNextReminder(now, hour = 7, minute = 45)

        assertEquals(target.timeInMillis - now.timeInMillis, delay)
    }
}
