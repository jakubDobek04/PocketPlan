package com.example.pocketplan.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Komunikat wyświetlany jako baner (zastępuje czarny snackbar). */
internal data class AppBanner(val id: Int, val text: String, val isError: Boolean)

/** Zielony (sukces) lub czerwony (błąd) baner, czytelny w trybie jasnym i ciemnym. */
@Composable
internal fun BannerMessage(text: String, isError: Boolean, modifier: Modifier = Modifier) {
    val light = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val background: Color
    val border: Color
    val content: Color
    if (isError) {
        background = if (light) Color(0xFFFDECEA) else Color(0xFF3E1C1C)
        border = if (light) Color(0xFFEF5350) else Color(0xFFE57373)
        content = if (light) Color(0xFFB71C1C) else Color(0xFFFFCDD2)
    } else {
        background = if (light) Color(0xFFE8F5E9) else Color(0xFF1B3A1F)
        border = if (light) Color(0xFF4CAF50) else Color(0xFF66BB6A)
        content = if (light) Color(0xFF1B5E20) else Color(0xFFA5D6A7)
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(background)
            .border(1.dp, border, RoundedCornerShape(8.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = content
        )
    }
}
