package com.example.pocketplan.notifications

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.pocketplan.MainActivity
import com.example.pocketplan.R

/** Tworzenie kanałów powiadomień i wysyłanie powiadomień lokalnych. */
object NotificationHelper {

    const val CHANNEL_EXPENSE_REMINDERS = "expense_reminders"
    const val CHANNEL_BUDGET_ALERTS = "budget_alerts"

    const val NOTIFICATION_ID_EXPENSE_REMINDER = 1001
    const val NOTIFICATION_ID_BUDGET_ALERT = 1002

    /** Rejestruje kanały powiadomień (wymagane od Androida 8.0 / API 26). */
    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_EXPENSE_REMINDERS,
                "Przypomnienia o wydatkach",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Codzienne przypomnienia o regularnym zapisywaniu wydatków."
            }
        )

        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_BUDGET_ALERTS,
                "Ostrzeżenia o budżecie",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Informacje o zbliżaniu się do limitu budżetowego lub jego przekroczeniu."
            }
        )
    }

    /** Czy aplikacja może teraz wyświetlać powiadomienia (uprawnienie + ustawienia systemowe). */
    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    /**
     * Powiadomienie-przypomnienie o regularnym zapisywaniu wydatków.
     * Zwraca true, gdy powiadomienie zostało faktycznie wyświetlone.
     */
    @SuppressLint("MissingPermission")
    fun postExpenseReminder(context: Context): Boolean {
        ensureChannels(context)
        if (!canPostNotifications(context)) return false

        val notification = NotificationCompat.Builder(context, CHANNEL_EXPENSE_REMINDERS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("Pamiętaj o zapisywaniu wydatków")
            .setContentText("Dodaj dzisiejsze wydatki do PocketPlan, aby kontrolować budżet.")
            .setStyle(
                NotificationCompat.BigTextStyle()
                    .bigText("Dodaj dzisiejsze wydatki do PocketPlan, aby kontrolować budżet.")
            )
            .setContentIntent(openAppIntent(context, NOTIFICATION_ID_EXPENSE_REMINDER))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_EXPENSE_REMINDER, notification)
            true
        }.getOrDefault(false)
    }

    /**
     * Powiadomienie o zbliżaniu się do limitu budżetowego lub jego przekroczeniu.
     * Zwraca true, gdy powiadomienie zostało faktycznie wyświetlone.
     */
    @SuppressLint("MissingPermission")
    fun postBudgetAlert(
        context: Context,
        usedPercent: Double,
        spent: Double,
        limit: Double
    ): Boolean {
        ensureChannels(context)
        if (!canPostNotifications(context)) return false

        val title = if (usedPercent >= 100.0) {
            "Przekroczono limit budżetu"
        } else {
            "Zbliżasz się do limitu budżetu"
        }
        val text = "Wykorzystano %.0f%% limitu (%.2f zł z %.2f zł w tym miesiącu)."
            .format(usedPercent, spent, limit)

        val notification = NotificationCompat.Builder(context, CHANNEL_BUDGET_ALERTS)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(openAppIntent(context, NOTIFICATION_ID_BUDGET_ALERT))
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        return runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID_BUDGET_ALERT, notification)
            true
        }.getOrDefault(false)
    }

    private fun openAppIntent(context: Context, requestCode: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
