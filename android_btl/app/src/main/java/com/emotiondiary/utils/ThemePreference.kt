package com.emotiondiary.utils

import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.preference.PreferenceManager

/**
 * ThemePreference — persists dark/light/system theme choice in SharedPreferences.
 *
 * Usage:
 *   ThemePreference.apply(context)        // call in Application.onCreate()
 *   ThemePreference.setDark(context, true/false/null)  // null = follow system
 */
object ThemePreference {

    private const val PREF_THEME = "theme_mode"
    private const val VALUE_DARK   = "dark"
    private const val VALUE_LIGHT  = "light"
    private const val VALUE_SYSTEM = "system"

    /**
     * Apply the saved theme preference.
     * Call once in EmotionDiaryApp.onCreate() before any Activity launches.
     */
    fun apply(context: Context) {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        when (prefs.getString(PREF_THEME, VALUE_SYSTEM)) {
            VALUE_DARK   -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            VALUE_LIGHT  -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            else         -> AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
        }
    }

    /**
     * Persist and immediately apply a theme choice.
     * @param isDark true = dark, false = light, null = follow system
     */
    fun set(context: Context, isDark: Boolean?) {
        val value = when (isDark) {
            true  -> VALUE_DARK
            false -> VALUE_LIGHT
            null  -> VALUE_SYSTEM
        }
        PreferenceManager.getDefaultSharedPreferences(context).edit()
            .putString(PREF_THEME, value)
            .apply()
        apply(context)
    }

    /** Returns the current saved theme: true=dark, false=light, null=system. */
    fun isDark(context: Context): Boolean? {
        val prefs = PreferenceManager.getDefaultSharedPreferences(context)
        return when (prefs.getString(PREF_THEME, VALUE_SYSTEM)) {
            VALUE_DARK  -> true
            VALUE_LIGHT -> false
            else        -> null
        }
    }
}
