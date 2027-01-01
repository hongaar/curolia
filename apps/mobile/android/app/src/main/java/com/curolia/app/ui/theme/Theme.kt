package com.curolia.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf

private val LocalCuroliaColors = staticCompositionLocalOf { LightColors }

/** The web app's colors, for what Material's own roles do not cover. */
object CuroliaTheme {
    val colors: CuroliaColors
        @Composable get() = LocalCuroliaColors.current
}

/** Wrap every native screen in this, so it follows the web app's colors and the theme the person chose. */
@Composable
fun CuroliaTheme(dark: Boolean = AppAppearance.dark(), content: @Composable () -> Unit) {
    val colors = if (dark) DarkColors else LightColors
    val scheme = if (dark) darkColorScheme() else lightColorScheme()
    CompositionLocalProvider(LocalCuroliaColors provides colors) {
        MaterialTheme(
            colorScheme = scheme.copy(
                background = colors.background,
                onBackground = colors.foreground,
                surface = colors.card,
                onSurface = colors.cardForeground,
                surfaceContainerLowest = colors.card,
                surfaceContainerLow = colors.card,
                surfaceContainer = colors.card,
                surfaceContainerHigh = colors.secondary,
                surfaceContainerHighest = colors.secondary,
                surfaceVariant = colors.muted,
                onSurfaceVariant = colors.mutedForeground,
                primary = colors.primary,
                onPrimary = colors.primaryForeground,
                secondary = colors.secondary,
                onSecondary = colors.secondaryForeground,
                secondaryContainer = colors.accent,
                onSecondaryContainer = colors.accentForeground,
                tertiary = colors.accentStrong,
                onTertiary = colors.accentStrongForeground,
                error = colors.destructive,
                outline = colors.ring,
                outlineVariant = colors.border,
            ),
            typography = CuroliaTypography,
            content = content,
        )
    }
}
