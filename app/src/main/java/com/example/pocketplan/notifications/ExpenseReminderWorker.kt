package com.example.pocketplan.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

/**
 * Codzienne przypomnienie o regularnym zapisywaniu wydatków.
 * Wysyłane w ustawionej przez użytkownika porze dnia (domyślnie 20:00).
 */
class ExpenseReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(
            NotificationPrefs.PREFS_NAME,
            Context.MODE_PRIVATE
        )
        // Warunek ponownie sprawdzany w momencie uruchomienia (ustawienia mogły się zmienić).
        if (!prefs.getBoolean(NotificationPrefs.KEY_EXPENSE_REMINDERS, false)) {
            return Result.success()
        }
        if (!NotificationHelper.canPostNotifications(applicationContext)) {
            return Result.success()
        }

        NotificationHelper.postExpenseReminder(applicationContext)
        return Result.success()
    }
}
