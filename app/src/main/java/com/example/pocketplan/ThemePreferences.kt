package com.example.pocketplan

import android.content.Context

internal object ThemePreferences {
    private const val PREF_NAME = "PocketPlanData"
    private const val KEY_DARK_THEME = "dark_theme"

    /** Zwraca null, gdy użytkownik jeszcze nie wybrał motywu. */
    fun get(context: Context): Boolean? {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return if (prefs.contains(KEY_DARK_THEME)) prefs.getBoolean(KEY_DARK_THEME, false) else null
    }

    fun set(context: Context, darkTheme: Boolean) {
        context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DARK_THEME, darkTheme)
            .apply()
    }
}
