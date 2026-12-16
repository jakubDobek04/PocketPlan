package com.example.pocketplan

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Pomocnicze operacje na dacie transakcji zapisanej jako tekst `dd.MM.yyyy`.
 *
 * Zamiast tworzyć `SimpleDateFormat` dla każdej transakcji (wolne przy dłuższej historii
 * i przy każdym odświeżeniu ekranu), datę rozbieramy bezpośrednio na części.
 */
object TransactionDates {

    /** Format zapisu daty w bazie – zawsze z cyframi ASCII, niezależnie od języka urządzenia. */
    const val PATTERN = "dd.MM.yyyy"

    private val regex = Regex("""^(\d{2})\.(\d{2})\.(\d{4})$""")

    /** Klucz miesiąca `yyyy-MM` (np. `2026-12`) lub null dla niepoprawnej daty. */
    fun monthKey(date: String?): String? {
        val match = date?.trim()?.let { regex.matchEntire(it) } ?: return null
        val (_, month, year) = match.destructured
        return "$year-$month"
    }

    /** Wartość do sortowania chronologicznego (`yyyyMMdd`), 0 dla niepoprawnej daty. */
    fun sortKey(date: String?): Int {
        val match = date?.trim()?.let { regex.matchEntire(it) } ?: return 0
        val (day, month, year) = match.destructured
        return (year + month + day).toIntOrNull() ?: 0
    }

    /** Klucz bieżącego miesiąca w formacie `yyyy-MM`. */
    fun currentMonthKey(): String = SimpleDateFormat("yyyy-MM", Locale.US).format(Date())

    /** Dzisiejsza data w formacie zapisu (`dd.MM.yyyy`). */
    fun today(): String = SimpleDateFormat(PATTERN, Locale.US).format(Date())
}
