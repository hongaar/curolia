package com.curolia.app.ui.theme

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Light, dark, or what the phone is set to: the web app's three themes, by its names for them. */
enum class Appearance(val id: String, val label: String) {
    Light("light", "Light"),
    Dark("dark", "Dark"),
    System("system", "System"),
}

/**
 * The theme the person chose. The web app tells it on every start and change (`useNativeTheme`);
 * the phone keeps it, so a native screen that shows before the web app has loaded is right too.
 */
object AppAppearance {
    var choice by mutableStateOf(Appearance.System)
        private set

    fun load(context: Context) {
        choice = named(prefs(context).getString(KEY, null))
    }

    fun choose(context: Context, id: String?) {
        choice = named(id)
        prefs(context).edit().putString(KEY, choice.id).apply()
    }

    fun named(id: String?): Appearance = Appearance.entries.firstOrNull { it.id == id } ?: Appearance.System

    @Composable
    fun dark(): Boolean = when (choice) {
        Appearance.Light -> false
        Appearance.Dark -> true
        Appearance.System -> isSystemInDarkTheme()
    }

    private fun prefs(context: Context) = context.getSharedPreferences("appearance", Context.MODE_PRIVATE)

    private const val KEY = "theme"
}
