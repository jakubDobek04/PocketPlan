package com.example.pocketplan

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object TransactionDates {

    const val PATTERN = "dd.MM.yyyy"

    private val regex = Regex("""^(\d{2})\.(\d{2})\.(\d{4})$""")

    fun monthKey(date: String?): String? {
        val match = date?.trim()?.let { regex.matchEntire(it) } ?: return null
        val (_, month, year) = match.destructured
        return "$year-$month"
    }

    fun sortKey(date: String?): Int {
        val match = date?.trim()?.let { regex.matchEntire(it) } ?: return 0
        val (day, month, year) = match.destructured
        return (year + month + day).toIntOrNull() ?: 0
    }

    fun currentMonthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    fun today(): String = SimpleDateFormat(PATTERN, Locale.US).format(Date())
}
