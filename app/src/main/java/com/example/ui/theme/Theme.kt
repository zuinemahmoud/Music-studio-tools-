package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) {
    SYSTEM("Auto"),
    DARK("Dark"),
    AMOLED("AMOLED"),
    LIGHT("Light"),
}

enum class AccentPalette(val label: String, val previewColor: Color, val tagline: String) {
    CYAN("Cyan", CyanPrimaryDark, "Studio Console"),
    AMBER("Amber", AmberPrimaryDark, "Analog Tape"),
    EMERALD("Emerald", EmeraldPrimaryDark, "Modular Synth"),
    VIOLET("Violet", VioletPrimaryDark, "Cosmic Pad"),
    ROSE("Rose", RosePrimaryDark, "Synthwave 80s"),
    COBALT("Cobalt", CobaltPrimaryDark, "Deep House"),
    CORAL("Coral", CoralPrimaryDark, "Sunset Lo-Fi"),
    LIME("Lime", LimePrimaryDark, "Acid 303"),
    GOLD("Gold", GoldPrimaryDark, "Luxury Analog"),
    TEAL("Teal", TealPrimaryDark, "Nordic Minimal"),
    CRIMSON("Crimson", CrimsonPrimaryDark, "MFTH Red"),
    MINT("Mint", MintPrimaryDark, "Arctic Ice"),
    COPPER("Copper", CopperPrimaryDark, "Vintage Brass"),
    ORCHID("Orchid", OrchidPrimaryDark, "Midnight Synth"),
}

val StudioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

private data class AccentTokens(
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondary: Color,
    val onSecondary: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val tertiary: Color,
    val onTertiary: Color,
)

private fun darkAccentTokens(accent: AccentPalette): AccentTokens = when (accent) {
    AccentPalette.CYAN -> AccentTokens(
        CyanPrimaryDark, CyanOnPrimaryDark, CyanContainerDark, CyanOnContainerDark,
        AmberPrimaryDark, AmberOnPrimaryDark, AmberContainerDark, AmberOnContainerDark,
        EmeraldPrimaryDark, EmeraldOnPrimaryDark,
    )
    AccentPalette.AMBER -> AccentTokens(
        AmberPrimaryDark, AmberOnPrimaryDark, AmberContainerDark, AmberOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark, CyanContainerDark, CyanOnContainerDark,
        EmeraldPrimaryDark, EmeraldOnPrimaryDark,
    )
    AccentPalette.EMERALD -> AccentTokens(
        EmeraldPrimaryDark, EmeraldOnPrimaryDark, EmeraldContainerDark, EmeraldOnContainerDark,
        AmberPrimaryDark, AmberOnPrimaryDark, AmberContainerDark, AmberOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark,
    )
    AccentPalette.VIOLET -> AccentTokens(
        VioletPrimaryDark, VioletOnPrimaryDark, VioletContainerDark, VioletOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark, CyanContainerDark, CyanOnContainerDark,
        EmeraldPrimaryDark, EmeraldOnPrimaryDark,
    )
    AccentPalette.ROSE -> AccentTokens(
        RosePrimaryDark, RoseOnPrimaryDark, RoseContainerDark, RoseOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark, CyanContainerDark, CyanOnContainerDark,
        AmberPrimaryDark, AmberOnPrimaryDark,
    )
    AccentPalette.COBALT -> AccentTokens(
        CobaltPrimaryDark, CobaltOnPrimaryDark, CobaltContainerDark, CobaltOnContainerDark,
        AmberPrimaryDark, AmberOnPrimaryDark, AmberContainerDark, AmberOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark,
    )
    AccentPalette.CORAL -> AccentTokens(
        CoralPrimaryDark, CoralOnPrimaryDark, CoralContainerDark, CoralOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark, CyanContainerDark, CyanOnContainerDark,
        EmeraldPrimaryDark, EmeraldOnPrimaryDark,
    )
    AccentPalette.LIME -> AccentTokens(
        LimePrimaryDark, LimeOnPrimaryDark, LimeContainerDark, LimeOnContainerDark,
        VioletPrimaryDark, VioletOnPrimaryDark, VioletContainerDark, VioletOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark,
    )
    AccentPalette.GOLD -> AccentTokens(
        GoldPrimaryDark, GoldOnPrimaryDark, GoldContainerDark, GoldOnContainerDark,
        TealPrimaryDark, TealOnPrimaryDark, TealContainerDark, TealOnContainerDark,
        AmberPrimaryDark, AmberOnPrimaryDark,
    )
    AccentPalette.TEAL -> AccentTokens(
        TealPrimaryDark, TealOnPrimaryDark, TealContainerDark, TealOnContainerDark,
        GoldPrimaryDark, GoldOnPrimaryDark, GoldContainerDark, GoldOnContainerDark,
        CobaltPrimaryDark, CobaltOnPrimaryDark,
    )
    AccentPalette.CRIMSON -> AccentTokens(
        CrimsonPrimaryDark, CrimsonOnPrimaryDark, CrimsonContainerDark, CrimsonOnContainerDark,
        AmberPrimaryDark, AmberOnPrimaryDark, AmberContainerDark, AmberOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark,
    )
    AccentPalette.MINT -> AccentTokens(
        MintPrimaryDark, MintOnPrimaryDark, MintContainerDark, MintOnContainerDark,
        CobaltPrimaryDark, CobaltOnPrimaryDark, CobaltContainerDark, CobaltOnContainerDark,
        TealPrimaryDark, TealOnPrimaryDark,
    )
    AccentPalette.COPPER -> AccentTokens(
        CopperPrimaryDark, CopperOnPrimaryDark, CopperContainerDark, CopperOnContainerDark,
        TealPrimaryDark, TealOnPrimaryDark, TealContainerDark, TealOnContainerDark,
        GoldPrimaryDark, GoldOnPrimaryDark,
    )
    AccentPalette.ORCHID -> AccentTokens(
        OrchidPrimaryDark, OrchidOnPrimaryDark, OrchidContainerDark, OrchidOnContainerDark,
        CyanPrimaryDark, CyanOnPrimaryDark, CyanContainerDark, CyanOnContainerDark,
        MintPrimaryDark, MintOnPrimaryDark,
    )
}

private fun lightAccentTokens(accent: AccentPalette): AccentTokens = when (accent) {
    AccentPalette.CYAN -> AccentTokens(
        CyanPrimaryLight, CyanOnPrimaryLight, CyanContainerLight, CyanOnContainerLight,
        AmberPrimaryLight, AmberOnPrimaryLight, AmberContainerLight, AmberOnContainerLight,
        EmeraldPrimaryLight, EmeraldOnPrimaryLight,
    )
    AccentPalette.AMBER -> AccentTokens(
        AmberPrimaryLight, AmberOnPrimaryLight, AmberContainerLight, AmberOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight, CyanContainerLight, CyanOnContainerLight,
        EmeraldPrimaryLight, EmeraldOnPrimaryLight,
    )
    AccentPalette.EMERALD -> AccentTokens(
        EmeraldPrimaryLight, EmeraldOnPrimaryLight, EmeraldContainerLight, EmeraldOnContainerLight,
        AmberPrimaryLight, AmberOnPrimaryLight, AmberContainerLight, AmberOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight,
    )
    AccentPalette.VIOLET -> AccentTokens(
        VioletPrimaryLight, VioletOnPrimaryLight, VioletContainerLight, VioletOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight, CyanContainerLight, CyanOnContainerLight,
        EmeraldPrimaryLight, EmeraldOnPrimaryLight,
    )
    AccentPalette.ROSE -> AccentTokens(
        RosePrimaryLight, RoseOnPrimaryLight, RoseContainerLight, RoseOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight, CyanContainerLight, CyanOnContainerLight,
        AmberPrimaryLight, AmberOnPrimaryLight,
    )
    AccentPalette.COBALT -> AccentTokens(
        CobaltPrimaryLight, CobaltOnPrimaryLight, CobaltContainerLight, CobaltOnContainerLight,
        AmberPrimaryLight, AmberOnPrimaryLight, AmberContainerLight, AmberOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight,
    )
    AccentPalette.CORAL -> AccentTokens(
        CoralPrimaryLight, CoralOnPrimaryLight, CoralContainerLight, CoralOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight, CyanContainerLight, CyanOnContainerLight,
        EmeraldPrimaryLight, EmeraldOnPrimaryLight,
    )
    AccentPalette.LIME -> AccentTokens(
        LimePrimaryLight, LimeOnPrimaryLight, LimeContainerLight, LimeOnContainerLight,
        VioletPrimaryLight, VioletOnPrimaryLight, VioletContainerLight, VioletOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight,
    )
    AccentPalette.GOLD -> AccentTokens(
        GoldPrimaryLight, GoldOnPrimaryLight, GoldContainerLight, GoldOnContainerLight,
        TealPrimaryLight, TealOnPrimaryLight, TealContainerLight, TealOnContainerLight,
        AmberPrimaryLight, AmberOnPrimaryLight,
    )
    AccentPalette.TEAL -> AccentTokens(
        TealPrimaryLight, TealOnPrimaryLight, TealContainerLight, TealOnContainerLight,
        GoldPrimaryLight, GoldOnPrimaryLight, GoldContainerLight, GoldOnContainerLight,
        CobaltPrimaryLight, CobaltOnPrimaryLight,
    )
    AccentPalette.CRIMSON -> AccentTokens(
        CrimsonPrimaryLight, CrimsonOnPrimaryLight, CrimsonContainerLight, CrimsonOnContainerLight,
        AmberPrimaryLight, AmberOnPrimaryLight, AmberContainerLight, AmberOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight,
    )
    AccentPalette.MINT -> AccentTokens(
        MintPrimaryLight, MintOnPrimaryLight, MintContainerLight, MintOnContainerLight,
        CobaltPrimaryLight, CobaltOnPrimaryLight, CobaltContainerLight, CobaltOnContainerLight,
        TealPrimaryLight, TealOnPrimaryLight,
    )
    AccentPalette.COPPER -> AccentTokens(
        CopperPrimaryLight, CopperOnPrimaryLight, CopperContainerLight, CopperOnContainerLight,
        TealPrimaryLight, TealOnPrimaryLight, TealContainerLight, TealOnContainerLight,
        GoldPrimaryLight, GoldOnPrimaryLight,
    )
    AccentPalette.ORCHID -> AccentTokens(
        OrchidPrimaryLight, OrchidOnPrimaryLight, OrchidContainerLight, OrchidOnContainerLight,
        CyanPrimaryLight, CyanOnPrimaryLight, CyanContainerLight, CyanOnContainerLight,
        MintPrimaryLight, MintOnPrimaryLight,
    )
}

private fun buildDarkColorScheme(accent: AccentPalette, amoled: Boolean): ColorScheme {
    val t = darkAccentTokens(accent)
    val bg = if (amoled) AmoledBg else ObsidianBg
    val surf = if (amoled) AmoledSurface else ObsidianSurface
    val surfVar = if (amoled) AmoledSurfaceVariant else ObsidianSurfaceVariant
    val surfHigh = if (amoled) AmoledSurfaceHigh else ObsidianSurfaceHigh
    val outline = if (amoled) AmoledOutline else ObsidianOutline
    val outlineVar = if (amoled) AmoledOutlineVariant else ObsidianOutlineVariant
    return darkColorScheme(
        primary = t.primary,
        onPrimary = t.onPrimary,
        primaryContainer = t.primaryContainer,
        onPrimaryContainer = t.onPrimaryContainer,
        secondary = t.secondary,
        onSecondary = t.onSecondary,
        secondaryContainer = t.secondaryContainer,
        onSecondaryContainer = t.onSecondaryContainer,
        tertiary = t.tertiary,
        onTertiary = t.onTertiary,
        background = bg,
        onBackground = ObsidianOnBg,
        surface = surf,
        onSurface = ObsidianOnBg,
        surfaceVariant = surfVar,
        onSurfaceVariant = ObsidianOnSurfaceVariant,
        surfaceContainerLowest = bg,
        surfaceContainerLow = surf,
        surfaceContainer = surfVar,
        surfaceContainerHigh = surfHigh,
        surfaceContainerHighest = outline,
        outline = outline,
        outlineVariant = outlineVar,
        error = StatusErrorDark,
        onError = Color(0xFF2B0007),
    )
}

private fun buildLightColorScheme(accent: AccentPalette): ColorScheme {
    val t = lightAccentTokens(accent)
    return lightColorScheme(
        primary = t.primary,
        onPrimary = t.onPrimary,
        primaryContainer = t.primaryContainer,
        onPrimaryContainer = t.onPrimaryContainer,
        secondary = t.secondary,
        onSecondary = t.onSecondary,
        secondaryContainer = t.secondaryContainer,
        onSecondaryContainer = t.onSecondaryContainer,
        tertiary = t.tertiary,
        onTertiary = t.onTertiary,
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

private fun TextStyle.scaled(factor: Float): TextStyle {
    val nextSize = if (fontSize != TextUnit.Unspecified) fontSize * factor else fontSize
    val nextLine = if (lineHeight != TextUnit.Unspecified) lineHeight * factor else lineHeight
    return copy(fontSize = nextSize, lineHeight = nextLine)
}

fun scaledTypography(textScale: Float): Typography {
    val factor = textScale.coerceIn(0.85f, 1.35f)
    if (factor == 1.0f) return MelodyLabTypography
    return Typography(
        displaySmall = MelodyLabTypography.displaySmall.scaled(factor),
        headlineMedium = MelodyLabTypography.headlineMedium.scaled(factor),
        headlineSmall = MelodyLabTypography.headlineSmall.scaled(factor),
        titleLarge = MelodyLabTypography.titleLarge.scaled(factor),
        titleMedium = MelodyLabTypography.titleMedium.scaled(factor),
        titleSmall = MelodyLabTypography.titleSmall.scaled(factor),
        bodyLarge = MelodyLabTypography.bodyLarge.scaled(factor),
        bodyMedium = MelodyLabTypography.bodyMedium.scaled(factor),
        bodySmall = MelodyLabTypography.bodySmall.scaled(factor),
        labelLarge = MelodyLabTypography.labelLarge.scaled(factor),
        labelMedium = MelodyLabTypography.labelMedium.scaled(factor),
        labelSmall = MelodyLabTypography.labelSmall.scaled(factor),
    )
}

@Composable
fun MelodyLabTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    accentPalette: AccentPalette = AccentPalette.CYAN,
    textScale: Float = 1.0f,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.LIGHT -> false
    }
    val colorScheme = if (isDark) {
        buildDarkColorScheme(accentPalette, amoled = themeMode == ThemeMode.AMOLED)
    } else {
        buildLightColorScheme(accentPalette)
    }
    val typography = remember(textScale) { scaledTypography(textScale) }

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
        typography = typography,
        shapes = StudioShapes,
        content = content,
    )
}
