package com.example.pocketplan.notifications

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters

class ExpenseReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val prefs = applicationContext.getSharedPreferences(
            NotificationPrefs.PREFS_NAME,
            Context.MODE_PRIVATE
        )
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
