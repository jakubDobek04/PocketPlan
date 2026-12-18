package com.example.pocketplan.ui

internal fun filterReminderTimeInput(raw: String): String =
    raw.map { if (it == '.' || it == ',') ':' else it }
        .filter { it.isDigit() || it == ':' }
        .joinToString("")
        .take(5)

internal fun parseReminderTime(input: String): Pair<Int, Int>? {
    val text = input.trim().replace('.', ':')
    val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(text)
        ?: Regex("""^(\d{2})(\d{2})$""").matchEntire(text)
        ?: return null
    val hour = match.groupValues[1].toInt()
    val minute = match.groupValues[2].toInt()
    if (hour !in 0..23 || minute !in 0..59) return null
    return hour to minute
}
