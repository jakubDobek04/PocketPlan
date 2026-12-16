package com.example.pocketplan.notifications

import android.content.Context
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import java.util.Calendar
import java.util.concurrent.TimeUnit

/** Planowanie i anulowanie cyklicznych powiadomień (WorkManager). */
object NotificationScheduler {

    private const val EXPENSE_REMINDER_WORK_NAME = "expense_reminder_daily"

    /** Włącza lub wyłącza codzienne przypomnienie o zapisywaniu wydatków. */
    fun syncExpenseReminder(context: Context, enabled: Boolean) {
        if (enabled) {
            scheduleExpenseReminder(context)
        } else {
            cancelExpenseReminder(context)
        }
    }

    /**
     * Planuje codzienne przypomnienie (okres 24 h). Godzina i minuta są odczytywane z ustawień,
     * pierwsze uruchomienie następuje w najbliższym wystąpieniu ustawionej pory dnia.
     */
    fun scheduleExpenseReminder(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(
            NotificationPrefs.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        val hour = prefs
            .getInt(NotificationPrefs.KEY_EXPENSE_REMINDER_HOUR, NotificationPrefs.DEFAULT_EXPENSE_REMINDER_HOUR)
            .coerceIn(0, 23)
        val minute = prefs
            .getInt(NotificationPrefs.KEY_EXPENSE_REMINDER_MINUTE, NotificationPrefs.DEFAULT_EXPENSE_REMINDER_MINUTE)
            .coerceIn(0, 59)

        val request = PeriodicWorkRequestBuilder<ExpenseReminderWorker>(1, TimeUnit.DAYS)
            .setInitialDelay(millisUntilNextReminder(hour = hour, minute = minute), TimeUnit.MILLISECONDS)
            .build()

        WorkManager.getInstance(context.applicationContext)
            .enqueueUniquePeriodicWork(
                EXPENSE_REMINDER_WORK_NAME,
                ExistingPeriodicWorkPolicy.UPDATE,
                request
            )
    }

    /** Anuluje codzienne przypomnienie. */
    fun cancelExpenseReminder(context: Context) {
        WorkManager.getInstance(context.applicationContext)
            .cancelUniqueWork(EXPENSE_REMINDER_WORK_NAME)
    }

    /** Liczba milisekund do najbliższego wystąpienia podanej pory dnia (`hour`:`minute`). */
    fun millisUntilNextReminder(
        now: Calendar = Calendar.getInstance(),
        hour: Int = NotificationPrefs.DEFAULT_EXPENSE_REMINDER_HOUR,
        minute: Int = NotificationPrefs.DEFAULT_EXPENSE_REMINDER_MINUTE
    ): Long {
        val next = (now.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, hour.coerceIn(0, 23))
            set(Calendar.MINUTE, minute.coerceIn(0, 59))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (next.timeInMillis <= now.timeInMillis) {
            next.add(Calendar.DAY_OF_YEAR, 1)
        }
        return next.timeInMillis - now.timeInMillis
    }
}
