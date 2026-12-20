package com.example.pocketplan.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color


@Composable
fun chartColors(darkTheme: Boolean): List<Color> {
    val scheme = MaterialTheme.colorScheme
    val supplemental = if (darkTheme) {
        listOf(
            Color(0xFFFFB963),
            Color(0xFF9FD8FF),
            Color(0xFFE4C86B),
            Color(0xFF8BD06F)
        )
    } else {
        listOf(
            Color(0xFF8A5100),
            Color(0xFF00668B),
            Color(0xFF6D5E00),
            Color(0xFF1B6E2A)
        )
    }

    return listOf(
        scheme.primary,
        scheme.secondary,
        scheme.tertiary,
        scheme.error
    ) + supplemental
}
