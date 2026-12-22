package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    DARK("Dark"),
    LIGHT("Light"),
}

enum class AccentPalette(val label: String, val previewColor: Color) {
    CYAN("Cyan", CyanPrimaryDark),
    AMBER("Amber", AmberPrimaryDark),
    EMERALD("Emerald", EmeraldPrimaryDark),
    VIOLET("Violet", VioletPrimaryDark),
}

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private fun buildDarkColorScheme(accent: AccentPalette) = when (accent) {
    AccentPalette.CYAN -> darkColorScheme(
        primary = CyanPrimaryDark,
        onPrimary = CyanOnPrimaryDark,
        primaryContainer = CyanContainerDark,
        onPrimaryContainer = CyanOnContainerDark,
        secondary = AmberPrimaryDark,
        onSecondary = AmberOnPrimaryDark,
        secondaryContainer = AmberContainerDark,
        onSecondaryContainer = AmberOnContainerDark,
        tertiary = EmeraldPrimaryDark,
        onTertiary = EmeraldOnPrimaryDark,
        background = ObsidianBg,
        onBackground = ObsidianOnBg,
        surface = ObsidianSurface,
        onSurface = ObsidianOnBg,
        surfaceVariant = ObsidianSurfaceVariant,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianSurfaceVariant,
        surfaceContainerHigh = ObsidianSurfaceHigh,
        surfaceContainerHighest = ObsidianOutline,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant,
        error = StatusErrorDark,
        onError = Color(0xFF2B0007),
    )
    AccentPalette.AMBER -> darkColorScheme(
        primary = AmberPrimaryDark,
        onPrimary = AmberOnPrimaryDark,
        primaryContainer = AmberContainerDark,
        onPrimaryContainer = AmberOnContainerDark,
        secondary = CyanPrimaryDark,
        onSecondary = CyanOnPrimaryDark,
        secondaryContainer = CyanContainerDark,
        onSecondaryContainer = CyanOnContainerDark,
        tertiary = EmeraldPrimaryDark,
        onTertiary = EmeraldOnPrimaryDark,
        background = ObsidianBg,
        onBackground = ObsidianOnBg,
        surface = ObsidianSurface,
        onSurface = ObsidianOnBg,
        surfaceVariant = ObsidianSurfaceVariant,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianSurfaceVariant,
        surfaceContainerHigh = ObsidianSurfaceHigh,
        surfaceContainerHighest = ObsidianOutline,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant,
        error = StatusErrorDark,
        onError = Color(0xFF2B0007),
    )
    AccentPalette.EMERALD -> darkColorScheme(
        primary = EmeraldPrimaryDark,
        onPrimary = EmeraldOnPrimaryDark,
        primaryContainer = EmeraldContainerDark,
        onPrimaryContainer = EmeraldOnContainerDark,
        secondary = AmberPrimaryDark,
        onSecondary = AmberOnPrimaryDark,
        secondaryContainer = AmberContainerDark,
        onSecondaryContainer = AmberOnContainerDark,
        tertiary = CyanPrimaryDark,
        onTertiary = CyanOnPrimaryDark,
        background = ObsidianBg,
        onBackground = ObsidianOnBg,
        surface = ObsidianSurface,
        onSurface = ObsidianOnBg,
        surfaceVariant = ObsidianSurfaceVariant,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianSurfaceVariant,
        surfaceContainerHigh = ObsidianSurfaceHigh,
        surfaceContainerHighest = ObsidianOutline,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant,
        error = StatusErrorDark,
        onError = Color(0xFF2B0007),
    )
    AccentPalette.VIOLET -> darkColorScheme(
        primary = VioletPrimaryDark,
        onPrimary = VioletOnPrimaryDark,
        primaryContainer = VioletContainerDark,
        onPrimaryContainer = VioletOnContainerDark,
        secondary = CyanPrimaryDark,
        onSecondary = CyanOnPrimaryDark,
        secondaryContainer = CyanContainerDark,
        onSecondaryContainer = CyanOnContainerDark,
        tertiary = EmeraldPrimaryDark,
        onTertiary = EmeraldOnPrimaryDark,
        background = ObsidianBg,
        onBackground = ObsidianOnBg,
        surface = ObsidianSurface,
        onSurface = ObsidianOnBg,
        surfaceVariant = ObsidianSurfaceVariant,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = ObsidianBg,
        surfaceContainerLow = ObsidianSurface,
        surfaceContainer = ObsidianSurfaceVariant,
        surfaceContainerHigh = ObsidianSurfaceHigh,
        surfaceContainerHighest = ObsidianOutline,
        outline = ObsidianOutline,
        outlineVariant = ObsidianOutlineVariant,
        error = StatusErrorDark,
        onError = Color(0xFF2B0007),
    )
}

private fun buildLightColorScheme(accent: AccentPalette) = when (accent) {
    AccentPalette.CYAN -> lightColorScheme(
        primary = CyanPrimaryLight,
        onPrimary = CyanOnPrimaryLight,
        primaryContainer = CyanContainerLight,
        onPrimaryContainer = CyanOnContainerLight,
        secondary = AmberPrimaryLight,
        onSecondary = AmberOnPrimaryLight,
        secondaryContainer = AmberContainerLight,
        onSecondaryContainer = AmberOnContainerLight,
        tertiary = EmeraldPrimaryLight,
        onTertiary = EmeraldOnPrimaryLight,
        background = PaperBg,
        onBackground = PaperOnBg,
        surface = PaperSurface,
        onSurface = PaperOnBg,
        surfaceVariant = PaperSurfaceVariant,
        onSurfaceVariant = PaperOnSurfaceVariant,
        surfaceContainerLowest = PaperSurface,
        surfaceContainerLow = PaperBg,
        surfaceContainer = PaperSurfaceVariant,
        surfaceContainerHigh = PaperSurfaceHigh,
        surfaceContainerHighest = PaperOutline,
        outline = PaperOutline,
        outlineVariant = PaperOutlineVariant,
        error = StatusErrorLight,
        onError = Color.White,
    )
    AccentPalette.AMBER -> lightColorScheme(
        primary = AmberPrimaryLight,
        onPrimary = AmberOnPrimaryLight,
        primaryContainer = AmberContainerLight,
        onPrimaryContainer = AmberOnContainerLight,
        secondary = CyanPrimaryLight,
        onSecondary = CyanOnPrimaryLight,
        secondaryContainer = CyanContainerLight,
        onSecondaryContainer = CyanOnContainerLight,
        tertiary = EmeraldPrimaryLight,
        onTertiary = EmeraldOnPrimaryLight,
        background = PaperBg,
        onBackground = PaperOnBg,
        surface = PaperSurface,
        onSurface = PaperOnBg,
        surfaceVariant = PaperSurfaceVariant,
        onSurfaceVariant = PaperOnSurfaceVariant,
        surfaceContainerLowest = PaperSurface,
        surfaceContainerLow = PaperBg,
        surfaceContainer = PaperSurfaceVariant,
        surfaceContainerHigh = PaperSurfaceHigh,
        surfaceContainerHighest = PaperOutline,
        outline = PaperOutline,
        outlineVariant = PaperOutlineVariant,
        error = StatusErrorLight,
        onError = Color.White,
    )
    AccentPalette.EMERALD -> lightColorScheme(
        primary = EmeraldPrimaryLight,
        onPrimary = EmeraldOnPrimaryLight,
        primaryContainer = EmeraldContainerLight,
        onPrimaryContainer = EmeraldOnContainerLight,
        secondary = AmberPrimaryLight,
        onSecondary = AmberOnPrimaryLight,
        secondaryContainer = AmberContainerLight,
        onSecondaryContainer = AmberOnContainerLight,
        tertiary = CyanPrimaryLight,
        onTertiary = CyanOnPrimaryLight,
        background = PaperBg,
        onBackground = PaperOnBg,
        surface = PaperSurface,
        onSurface = PaperOnBg,
        surfaceVariant = PaperSurfaceVariant,
        onSurfaceVariant = PaperOnSurfaceVariant,
        surfaceContainerLowest = PaperSurface,
        surfaceContainerLow = PaperBg,
        surfaceContainer = PaperSurfaceVariant,
        surfaceContainerHigh = PaperSurfaceHigh,
        surfaceContainerHighest = PaperOutline,
        outline = PaperOutline,
        outlineVariant = PaperOutlineVariant,
        error = StatusErrorLight,
        onError = Color.White,
    )
    AccentPalette.VIOLET -> lightColorScheme(
        primary = VioletPrimaryLight,
        onPrimary = VioletOnPrimaryLight,
        primaryContainer = VioletContainerLight,
        onPrimaryContainer = VioletOnContainerLight,
        secondary = CyanPrimaryLight,
        onSecondary = CyanOnPrimaryLight,
        secondaryContainer = CyanContainerLight,
        onSecondaryContainer = CyanOnContainerLight,
        tertiary = EmeraldPrimaryLight,
        onTertiary = EmeraldOnPrimaryLight,
        background = PaperBg,
        onBackground = PaperOnBg,
        surface = PaperSurface,
        onSurface = PaperOnBg,
        surfaceVariant = PaperSurfaceVariant,
        onSurfaceVariant = PaperOnSurfaceVariant,
        surfaceContainerLowest = PaperSurface,
        surfaceContainerLow = PaperBg,
        surfaceContainer = PaperSurfaceVariant,
        surfaceContainerHigh = PaperSurfaceHigh,
        surfaceContainerHighest = PaperOutline,
        outline = PaperOutline,
        outlineVariant = PaperOutlineVariant,
        error = StatusErrorLight,
        onError = Color.White,
    )
}

@Composable
fun MelodyLabTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.CYAN,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (isDark) buildDarkColorScheme(accentPalette) else buildLightColorScheme(accentPalette)

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = MelodyLabTypography,
        shapes = StudioShapes,
        content = content,
    )
}
