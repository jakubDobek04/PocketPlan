package com.example.pocketplan.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val LightColors = lightColorScheme(
    primary = Color(0xFF1B6E2A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFB7F0A8),
    onPrimaryContainer = Color(0xFF002204),
    secondary = Color(0xFF4C662B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEDA3),
    onSecondaryContainer = Color(0xFF102000),
    tertiary = Color(0xFF8A5100),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFDDB8),
    onTertiaryContainer = Color(0xFF2C1600),
    background = Color(0xFFF7FBF3),
    onBackground = Color(0xFF0A0D0A),
    surface = Color(0xFFF7FBF3),
    onSurface = Color(0xFF0A0D0A),
    surfaceVariant = Color(0xFFDDE6D8),
    onSurfaceVariant = Color(0xFF1F261E),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF1F6EC),
    surfaceContainer = Color(0xFFEBF1E6),
    surfaceContainerHigh = Color(0xFFE5EBE0),
    surfaceContainerHighest = Color(0xFFDFE5DB),
    outline = Color(0xFF6F7A6C),
    outlineVariant = Color(0xFFC0C9BC),
    error = Color(0xFFBA1A1A),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),
    inverseSurface = Color(0xFF2D322C),
    inverseOnSurface = Color(0xFFEFF2EA),
    inversePrimary = Color(0xFF7FD97A),
    scrim = Color(0xFF000000)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF7FD97A),
    onPrimary = Color(0xFF00390A),
    primaryContainer = Color(0xFF1B5E20),
    onPrimaryContainer = Color(0xFFB7F0A8),
    secondary = Color(0xFFB2D18A),
    onSecondary = Color(0xFF1F3701),
    secondaryContainer = Color(0xFF354E16),
    onSecondaryContainer = Color(0xFFCDEDA3),
    tertiary = Color(0xFFFFB963),
    onTertiary = Color(0xFF482900),
    tertiaryContainer = Color(0xFF693C00),
    onTertiaryContainer = Color(0xFFFFDDB8),
    background = Color(0xFF101410),
    onBackground = Color(0xFFE1E4DC),
    surface = Color(0xFF101410),
    onSurface = Color(0xFFE1E4DC),
    surfaceVariant = Color(0xFF424940),
    onSurfaceVariant = Color(0xFFC2C9BC),
    surfaceContainerLowest = Color(0xFF0B0F0B),
    surfaceContainerLow = Color(0xFF181C17),
    surfaceContainer = Color(0xFF1C201B),
    surfaceContainerHigh = Color(0xFF272B25),
    surfaceContainerHighest = Color(0xFF323630),
    outline = Color(0xFF8C9388),
    outlineVariant = Color(0xFF424940),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),
    inverseSurface = Color(0xFFE1E4DC),
    inverseOnSurface = Color(0xFF2D322C),
    inversePrimary = Color(0xFF1B6E2A),
    scrim = Color(0xFF000000)
)

@Composable
fun PocketPlanTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColors else LightColors

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography(),
        content = content
    )
}
