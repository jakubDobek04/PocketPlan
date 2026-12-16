package com.example.pocketplan.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Kolory danych nie są tokenami interfejsu, dlatego wykresy łączą role M3
 * z uzupełniającą paletą utrzymaną w chłodnej, bezróżowej tonacji.
 */
@Composable
fun chartColors(darkTheme: Boolean): List<Color> {
    val scheme = MaterialTheme.colorScheme
    val supplemental = if (darkTheme) {
        listOf(
            Color(0xFFFFB86B),
            Color(0xFFAAC7FF),
            Color(0xFFD8C38D),
            Color(0xFF8FD3A0)
        )
    } else {
        listOf(
            Color(0xFF8B5000),
            Color(0xFF3F618C),
            Color(0xFF6E5B30),
            Color(0xFF4E6E4E)
        )
    }

    return listOf(
        scheme.primary,
        scheme.secondary,
        scheme.tertiary,
        scheme.error
    ) + supplemental
}
