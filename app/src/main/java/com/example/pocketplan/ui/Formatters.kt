package com.example.pocketplan.ui

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Paid
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pocketplan.data.CategoryWithUsage
import com.example.pocketplan.notifications.NotificationHelper
import com.example.pocketplan.ui.theme.PocketPlanTheme
import com.example.pocketplan.ui.theme.chartColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.pocketplan.*
import com.example.pocketplan.data.*

// Wspólne formatowanie i parsowanie kwot oraz dat.
internal const val MAX_AMOUNT = 10_000_000.0
internal const val MAX_DESCRIPTION_LENGTH = 100

internal fun filterAmountInput(input: String): String {
    var separatorUsed = false
    var decimals = 0
    return buildString {
        input.forEach { char ->
            when {
                char in '0'..'9' && !separatorUsed -> if (length < 9) append(char)
                char in '0'..'9' && decimals < 2 -> {
                    append(char)
                    decimals++
                }
                (char == ',' || char == '.') && !separatorUsed -> {
                    append(',')
                    separatorUsed = true
                }
            }
        }
    }
}

internal fun parseAmount(input: String): Double? =
    input.replace(',', '.').toDoubleOrNull()?.let { Math.round(it * 100.0) / 100.0 }

internal fun formatMoney(value: Double): String = "%,.2f zł".format(polishLocale, value)

internal fun formatSignedMoney(value: Double): String =
    if (value < 0) "−${formatMoney(-value)}" else "+${formatMoney(value)}"

internal fun shiftMonthKey(key: String, months: Int): String {
    val format = SimpleDateFormat("yyyy-MM", Locale.US)
    val calendar = Calendar.getInstance().apply {
        time = try {
            format.parse(key)
        } catch (_: Exception) {
            null
        } ?: Date()
        set(Calendar.DAY_OF_MONTH, 1)
        add(Calendar.MONTH, months)
    }
    return format.format(calendar.time)
}

internal val polishLocale: Locale = Locale.Builder().setLanguage("pl").setRegion("PL").build()

internal fun currentMonthLabel(): String =
    SimpleDateFormat("LLLL yyyy", polishLocale).format(Date())

internal fun monthLabelFromKey(key: String): String {
    val date = try {
        SimpleDateFormat("yyyy-MM", Locale.US).parse(key)
    } catch (_: Exception) {
        null
    } ?: Date()
    return SimpleDateFormat("LLLL yyyy", polishLocale).format(date)
}

internal fun currentDateString(): String = TransactionDates.today()

internal fun dateStringToUtcMillis(date: String): Long? =
    try {
        SimpleDateFormat(TransactionDates.PATTERN, Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.parse(date)?.time
    } catch (_: Exception) {
        null
    }

internal fun millisToDateString(millis: Long): String =
    SimpleDateFormat(TransactionDates.PATTERN, Locale.US).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }.format(Date(millis))

internal fun transactionsCountLabel(count: Int): String {
    val last = count % 10
    val lastTwo = count % 100
    return when {
        count == 1 -> "1 transakcja"
        last in 2..4 && lastTwo !in 12..14 -> "$count transakcje"
        else -> "$count transakcji"
    }
}

internal fun formatAmountInput(value: Double, showZero: Boolean = false): String {
    if (value <= 0.0 && !showZero) return ""
    return if (value % 1.0 == 0.0) {
        value.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", value).trimEnd('0').replace('.', ',')
    }
}
