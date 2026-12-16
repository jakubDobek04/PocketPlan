package com.example.pocketplan.notifications

import android.content.Context
import com.example.pocketplan.Transaction
import com.example.pocketplan.TransactionDates

/**
 * Sprawdza, czy wykorzystanie miesięcznego limitu budżetu osiągnęło progu powiadomienia
 * i wysyła ostrzeżenie. Każdy próg powiadomienia jest zgłaszany raz w miesiącu kalendarzowym;
 * gdy wykorzystanie spadnie poniżej progu, znacznik jest resetowany.
 */
object BudgetAlertChecker {

    fun checkAndNotify(
        context: Context,
        transactions: List<Transaction>,
        limit: Double,
        alertsEnabled: Boolean,
        thresholdPercent: Int
    ) {
        val prefs = context.getSharedPreferences(NotificationPrefs.PREFS_NAME, Context.MODE_PRIVATE)

        if (!alertsEnabled || limit <= 0.0) {
            clearSent(prefs)
            return
        }

        val monthKey = TransactionDates.currentMonthKey()
        val spent = transactions
            .filter { it.isExpense && TransactionDates.monthKey(it.date) == monthKey }
            .sumOf { it.amount }
        val usedPercent = spent / limit * 100.0
        val sentKey = "$monthKey|$thresholdPercent"

        if (usedPercent >= thresholdPercent) {
            if (prefs.getString(NotificationPrefs.KEY_BUDGET_ALERT_SENT, null) != sentKey) {
                val posted = NotificationHelper.postBudgetAlert(context, usedPercent, spent, limit)
                if (posted) {
                    prefs.edit().putString(NotificationPrefs.KEY_BUDGET_ALERT_SENT, sentKey).apply()
                }
            }
        } else {
            clearSent(prefs)
        }
    }

    private fun clearSent(prefs: android.content.SharedPreferences) {
        if (prefs.getString(NotificationPrefs.KEY_BUDGET_ALERT_SENT, null) != null) {
            prefs.edit().remove(NotificationPrefs.KEY_BUDGET_ALERT_SENT).apply()
        }
    }
}
