package com.example.pocketplan.ui

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import com.example.pocketplan.*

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
