package com.example.pocketplan

import android.content.res.Configuration
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.example.pocketplan.notifications.NotificationHelper
import com.example.pocketplan.ui.MainAppScreen
import com.example.pocketplan.ui.theme.PocketPlanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val savedDarkTheme = ThemePreferences.get(this)
        val systemDarkTheme = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        val initialDarkTheme = savedDarkTheme ?: systemDarkTheme

        if (savedDarkTheme != null) {
            setTheme(
                if (initialDarkTheme) R.style.Theme_PocketPlan_Dark else R.style.Theme_PocketPlan_Light
            )
        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                lightScrim = android.graphics.Color.TRANSPARENT,
                darkScrim = android.graphics.Color.TRANSPARENT
            ) { initialDarkTheme },
            navigationBarStyle = SystemBarStyle.auto(
                lightScrim = android.graphics.Color.argb(0xe6, 0xFF, 0xFF, 0xFF),
                darkScrim = android.graphics.Color.argb(0x80, 0x1b, 0x1b, 0x1b)
            ) { initialDarkTheme }
        )

        super.onCreate(savedInstanceState)
        NotificationHelper.ensureChannels(this)
        setContent {
            val context = LocalContext.current
            var darkThemeOverride by remember { mutableStateOf(savedDarkTheme) }
            val darkTheme = darkThemeOverride ?: isSystemInDarkTheme()

            PocketPlanTheme(darkTheme = darkTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MainAppScreen(
                        darkTheme = darkTheme,
                        onDarkThemeChange = { enabled ->
                            darkThemeOverride = enabled
                            ThemePreferences.set(context, enabled)
                        }
                    )
                }
            }
        }
    }
}
