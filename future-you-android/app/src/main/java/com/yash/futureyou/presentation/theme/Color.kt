package com.yash.futureyou.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// =============================================================================
// FUTURE YOU COLOR SYSTEM
// Based on DESIGN.md: warm paper, ink text, single green accent, no gradients
// =============================================================================

// --- Light Theme (Primary - only supported theme per DESIGN.md) ---
internal val LightColors = lightColorScheme(
    // Primary - Deep Teal Green (DESIGN.md: HSL 167 76% 28% = #117E66)
    primary = Color(0xFF117E66),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7ECE0),
    onPrimaryContainer = Color(0xFF063A2F),

    // Secondary - Muted warm grey (for subtle accents only)
    secondary = Color(0xFF6B6B6B),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF0F0F0),
    onSecondaryContainer = Color(0xFF1E1E1E),

    // Tertiary - Not used (no third brand color)
    tertiary = Color(0xFF117E66),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB7ECE0),
    onTertiaryContainer = Color(0xFF063A2F),

    // Error - Standard Material red
    error = Color(0xFFBA1A1A),
    onError = Color.White,
    errorContainer = Color(0xFFFFDAD6),
    onErrorContainer = Color(0xFF410002),

    // Background - Warm paper (DESIGN.md: 40 20% 98% = #FAF8F5)
    background = Color(0xFFFAF8F5),
    onBackground = Color(0xFF1E1E1E), // Ink (DESIGN.md: 220 20% 12%)

    // Surface - Pure white (DESIGN.md: --card: 0 0% 100%)
    surface = Color.White,
    onSurface = Color(0xFF1E1E1E),

    // Surface variants for elevation
    surfaceDim = Color(0xFFF0EDE8),
    surfaceBright = Color.White,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF5F3F0),
    surfaceContainer = Color(0xFFEEECE7),
    surfaceContainerHigh = Color(0xFFE7E5E0),
    surfaceContainerHighest = Color(0xFFE0DEDA),

    // Outline - Hairline rules (DESIGN.md: --border: 220 14% 88% = #DBD8D5)
    outline = Color(0xFFDBD8D5),
    outlineVariant = Color(0xFFE8E5E2),

    // Inverse (for dialogs on dark)
    inverseSurface = Color(0xFF1E1E1E),
    inverseOnSurface = Color(0xFFFAF8F5),
    inversePrimary = Color(0xFFB7ECE0),

    // Scrim
    scrim = Color(0x52000000),

    // Surface tint (disabled - no elevation color shift)
    surfaceTint = Color.Transparent,
)

// --- Dark Theme (Tokens kept in sync per DESIGN.md, but not exposed to users) ---
internal val DarkColors = darkColorScheme(
    primary = Color(0xFFB7ECE0),
    onPrimary = Color(0xFF063A2F),
    primaryContainer = Color(0xFF117E66),
    onPrimaryContainer = Color(0xFFB7ECE0),

    secondary = Color(0xFFB0B0B0),
    onSecondary = Color(0xFF1E1E1E),
    secondaryContainer = Color(0xFF333333),
    onSecondaryContainer = Color(0xFFF0F0F0),

    tertiary = Color(0xFFB7ECE0),
    onTertiary = Color(0xFF063A2F),
    tertiaryContainer = Color(0xFF117E66),
    onTertiaryContainer = Color(0xFFB7ECE0),

    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005),
    errorContainer = Color(0xFF93000A),
    onErrorContainer = Color(0xFFFFDAD6),

    background = Color(0xFF1E1E1E),
    onBackground = Color(0xFFFAF8F5),

    surface = Color(0xFF1E1E1E),
    onSurface = Color(0xFFFAF8F5),

    surfaceDim = Color(0xFF141414),
    surfaceBright = Color(0xFF2A2A2A),
    surfaceContainerLowest = Color(0xFF181818),
    surfaceContainerLow = Color(0xFF222222),
    surfaceContainer = Color(0xFF262626),
    surfaceContainerHigh = Color(0xFF2A2A2A),
    surfaceContainerHighest = Color(0xFF2E2E2E),

    outline = Color(0xFF7A7A7A),
    outlineVariant = Color(0xFF4A4A4A),

    inverseSurface = Color(0xFFFAF8F5),
    inverseOnSurface = Color(0xFF1E1E1E),
    inversePrimary = Color(0xFF117E66),

    scrim = Color(0x52000000),
    surfaceTint = Color.Transparent,
)

// --- Semantic Colors (for specific UI states) ---
object SemanticColors {
    // Warning / Streak - Amber (DESIGN.md: 32 90% 42% = #E8A81A)
    val Warning = Color(0xFFE8A81A)
    val WarningContainer = Color(0xFFFFF3D4)
    val OnWarning = Color(0xFF3D2A00)

    // Destructive - Red (DESIGN.md: 0 72% 46% = #BA1A1A)
    val Destructive = Color(0xFFBA1A1A)
    val DestructiveContainer = Color(0xFFFFDAD6)
    val OnDestructive = Color.White

    // Success - Green (same as primary)
    val Success = Color(0xFF117E66)
    val SuccessContainer = Color(0xFFB7ECE0)
    val OnSuccess = Color.White

    // Muted text (DESIGN.md: --muted-foreground: 220 10% 38% = #6B6B6B)
    val MutedForeground = Color(0xFF6B6B6B)
    val MutedBackground = Color(0xFFF5F3F0)

    // Tabular numbers color (same as onBackground)
    val TabularNumbers = Color(0xFF1E1E1E)
}

// --- Dynamic Color Scheme Provider ---
@Composable
fun provideColorScheme(isSystemInDarkTheme: Boolean): ColorScheme {
    // DESIGN.md: "Dark mode: the app ships a .dark token set, but no toggle is exposed,
    // so only the light theme is a supported surface today."
    // We respect system setting but only light is fully supported.
    return if (isSystemInDarkTheme) DarkColors else LightColors
}