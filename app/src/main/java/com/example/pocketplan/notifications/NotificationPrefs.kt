package com.example.pocketplan.notifications

/** Wspólne nazwy pliku i kluczy SharedPreferences dla ustawień powiadomień. */
object NotificationPrefs {
    const val PREFS_NAME = "PocketPlanData"

    const val KEY_EXPENSE_REMINDERS = "expense_reminders"
    const val KEY_EXPENSE_REMINDER_HOUR = "expense_reminder_hour"
    const val KEY_EXPENSE_REMINDER_MINUTE = "expense_reminder_minute"
    const val KEY_BUDGET_ALERTS = "budget_alerts"
    const val KEY_BUDGET_ALERT_THRESHOLD = "budget_alert_threshold"
    const val KEY_BUDGET_ALERT_SENT = "budget_alert_sent_key"

    const val DEFAULT_BUDGET_ALERT_THRESHOLD = 80
    const val DEFAULT_EXPENSE_REMINDER_HOUR = 20
    const val DEFAULT_EXPENSE_REMINDER_MINUTE = 0
}
