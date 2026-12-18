package com.yash.futureyou.presentation.designsystem

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// =============================================================================
// THE FUTURE YOU DESIGN SYSTEM — COLOR TOKENS
// Single source of truth: frontend/src/index.css (HSL converted exactly)
// =============================================================================

object BrandPalette {
    // Light mode website tokens
    val PaperBackground = Color(0xFFFBFAF9)       // --background: 40 20% 98%
    val InkForeground = Color(0xFF181D25)         // --foreground: 220 20% 12%
    val PureCard = Color(0xFFFFFFFF)              // --card: 0 0% 100%
    val EmeraldPrimary = Color(0xFF117E66)        // --primary: 167 76% 28%
    val EmeraldDark = Color(0xFF0D6350)           // --brand-green-dark: 167 76% 22%
    val EmeraldLight = Color(0xFFE2F3EF)          // --brand-green-light: 167 40% 92%
    val EmeraldSoft = Color(0xFFEBF4F2)           // --secondary: 167 30% 94%
    val EmeraldOnSoft = Color(0xFF165A4B)         // --secondary-foreground: 167 60% 22%
    val MutedSurface = Color(0xFFF4F3F0)          // --muted: 40 15% 95%
    val MutedForeground = Color(0xFF575E6B)       // --muted-foreground: 220 10% 38%
    val SlateAccent = Color(0xFF1D6CA5)           // --accent / --info: 205 70% 38%
    val WarningAmber = Color(0xFFB8670A)          // --warning: 32 90% 38%
    val DestructiveRed = Color(0xFFCA2121)        // --destructive: 0 72% 46%
    val BorderLight = Color(0xFFDCDFE5)           // --border: 220 14% 88%
    val InputLight = Color(0xFFD0D4DC)            // --input: 220 14% 84%

    // Dark mode website tokens (intentional deep charcoal, not inverted light)
    val DarkBackground = Color(0xFF15181E)        // --background: 220 16% 10%
    val DarkCard = Color(0xFF1C1F26)              // --card: 220 16% 13%
    val DarkSurfaceLow = Color(0xFF191C23)
    val DarkSurfaceContainer = Color(0xFF23272F)
    val DarkSurfaceHigh = Color(0xFF272C34)       // --secondary / --muted: 220 14% 18%
    val DarkSurfaceHighest = Color(0xFF2E333D)
    val DarkForeground = Color(0xFFF7F5F3)        // --foreground: 40 20% 96%
    val DarkMutedForeground = Color(0xFFBFBAB0)   // --muted-foreground: 40 10% 72%
    val DarkPrimary = Color(0xFF2EB89A)           // --primary: 167 60% 45%
    val DarkOnPrimary = Color(0xFF101614)
    val DarkPrimaryContainer = Color(0xFF183A33)
    val DarkOnPrimaryContainer = Color(0xFFA8E6D8)
    val DarkAccent = Color(0xFF49A0DF)            // --accent: 205 70% 58%
    val DarkWarning = Color(0xFFF6A823)
    val DarkDestructive = Color(0xFFE55858)
    val DarkBorder = Color(0xFF353A46)            // --border: 220 14% 24%
    val DarkInput = Color(0xFF3D4451)             // --input: 220 14% 28%
}

val FutureYouLightColorScheme: ColorScheme = lightColorScheme(
    primary = BrandPalette.EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = BrandPalette.EmeraldLight,
    onPrimaryContainer = Color(0xFF0A4739),

    secondary = BrandPalette.EmeraldSoft,
    onSecondary = BrandPalette.EmeraldOnSoft,
    secondaryContainer = BrandPalette.MutedSurface,
    onSecondaryContainer = BrandPalette.InkForeground,

    tertiary = BrandPalette.SlateAccent,
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE3F0FA),
    onTertiaryContainer = Color(0xFF0C3C61),

    error = BrandPalette.DestructiveRed,
    onError = Color.White,
    errorContainer = Color(0xFFFDEAEA),
    onErrorContainer = Color(0xFF6B1010),

    background = BrandPalette.PaperBackground,
    onBackground = BrandPalette.InkForeground,

    surface = BrandPalette.PureCard,
    onSurface = BrandPalette.InkForeground,
    surfaceVariant = BrandPalette.MutedSurface,
    onSurfaceVariant = BrandPalette.MutedForeground,

    surfaceDim = Color(0xFFECEAE4),
    surfaceBright = BrandPalette.PureCard,
    surfaceContainerLowest = BrandPalette.PureCard,
    surfaceContainerLow = Color(0xFFF6F5F2),
    surfaceContainer = BrandPalette.MutedSurface,
    surfaceContainerHigh = Color(0xFFECEAE5),
    surfaceContainerHighest = Color(0xFFE2E0DA),

    outline = BrandPalette.BorderLight,
    outlineVariant = Color(0xFFE9EBEF),

    inverseSurface = BrandPalette.DarkCard,
    inverseOnSurface = BrandPalette.DarkForeground,
    inversePrimary = BrandPalette.DarkPrimary,
    scrim = Color(0x66181D25),
    surfaceTint = Color.Transparent
)

val FutureYouDarkColorScheme: ColorScheme = darkColorScheme(
    primary = BrandPalette.DarkPrimary,
    onPrimary = BrandPalette.DarkOnPrimary,
    primaryContainer = BrandPalette.DarkPrimaryContainer,
    onPrimaryContainer = BrandPalette.DarkOnPrimaryContainer,

    secondary = BrandPalette.DarkSurfaceHigh,
    onSecondary = BrandPalette.DarkForeground,
    secondaryContainer = Color(0xFF21262E),
    onSecondaryContainer = BrandPalette.DarkForeground,

    tertiary = BrandPalette.DarkAccent,
    onTertiary = Color(0xFF0E1B26),
    tertiaryContainer = Color(0xFF173146),
    onTertiaryContainer = Color(0xFFC5E3FA),

    error = BrandPalette.DarkDestructive,
    onError = Color(0xFF260909),
    errorContainer = Color(0xFF3E1C1E),
    onErrorContainer = Color(0xFFFFCFCB),

    background = BrandPalette.DarkBackground,
    onBackground = BrandPalette.DarkForeground,

    surface = BrandPalette.DarkCard,
    onSurface = BrandPalette.DarkForeground,
    surfaceVariant = BrandPalette.DarkSurfaceHigh,
    onSurfaceVariant = BrandPalette.DarkMutedForeground,

    surfaceDim = Color(0xFF111419),
    surfaceBright = Color(0xFF2A2F38),
    surfaceContainerLowest = Color(0xFF12151B),
    surfaceContainerLow = BrandPalette.DarkSurfaceLow,
    surfaceContainer = BrandPalette.DarkSurfaceContainer,
    surfaceContainerHigh = BrandPalette.DarkSurfaceHigh,
    surfaceContainerHighest = BrandPalette.DarkSurfaceHighest,

    outline = BrandPalette.DarkBorder,
    outlineVariant = Color(0xFF282D37),

    inverseSurface = BrandPalette.PaperBackground,
    inverseOnSurface = BrandPalette.InkForeground,
    inversePrimary = BrandPalette.EmeraldPrimary,
    scrim = Color(0x99000000),
    surfaceTint = Color.Transparent
)

@Immutable
data class ExtendedColors(
    val isDark: Boolean,
    val brandPrimary: Color,
    val brandPrimaryDeep: Color,
    val brandPrimarySoft: Color,
    val wordmarkPrimary: Color,
    val wordmarkAccent: Color,
    val success: Color,
    val successContainer: Color,
    val onSuccessContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val onWarningContainer: Color,
    val info: Color,
    val infoContainer: Color,
    val onInfoContainer: Color,
    val destructive: Color,
    val destructiveContainer: Color,
    val mutedText: Color,
    val subtleDivider: Color,
    val selectedCardFill: Color,
    val selectedCardBorder: Color,
    val floatingNavBg: Color,
    val floatingNavBorder: Color,
    val navInactiveIcon: Color,
    val disabledBg: Color,
    val disabledContent: Color,
    val glowTop: Color,
    val glowSecondary: Color,
    val companionBody: Color,
    val companionBodyDeep: Color,
    val companionHighlight: Color,
    val companionCheek: Color,
    val companionFace: Color,
    val companionRing: Color,
    val recordingStageTop: Color,
    val recordingStageBottom: Color
) {
    val heroGradient: Brush
        get() = Brush.verticalGradient(listOf(glowTop, Color.Transparent))

    val primaryButtonGradient: Brush
        get() = Brush.horizontalGradient(listOf(brandPrimary, brandPrimaryDeep))

    val recordingStageGradient: Brush
        get() = Brush.verticalGradient(listOf(recordingStageTop, recordingStageBottom))
}

val LightExtendedColors = ExtendedColors(
    isDark = false,
    brandPrimary = BrandPalette.EmeraldPrimary,
    brandPrimaryDeep = BrandPalette.EmeraldDark,
    brandPrimarySoft = BrandPalette.EmeraldLight,
    wordmarkPrimary = BrandPalette.InkForeground,
    wordmarkAccent = BrandPalette.EmeraldPrimary,
    success = BrandPalette.EmeraldPrimary,
    successContainer = Color(0xFFE2F3EF),
    onSuccessContainer = Color(0xFF0A4739),
    warning = BrandPalette.WarningAmber,
    warningContainer = Color(0xFFFEF2DC),
    onWarningContainer = Color(0xFF6B3A00),
    info = BrandPalette.SlateAccent,
    infoContainer = Color(0xFFE4F0FA),
    onInfoContainer = Color(0xFF0E4068),
    destructive = BrandPalette.DestructiveRed,
    destructiveContainer = Color(0xFFFCE9E9),
    mutedText = BrandPalette.MutedForeground,
    subtleDivider = Color(0xFFE8EAEF),
    selectedCardFill = Color(0xFFEDF7F4),
    selectedCardBorder = BrandPalette.EmeraldPrimary,
    floatingNavBg = Color(0xF5FFFFFF),
    floatingNavBorder = Color(0xFFDCDFE5),
    navInactiveIcon = Color(0xFF6B7280),
    disabledBg = Color(0xFFE7E9EE),
    disabledContent = Color(0xFF8C93A0),
    glowTop = Color(0x22117E66),
    glowSecondary = Color(0x161D6CA5),
    companionBody = Color(0xFF149479),
    companionBodyDeep = Color(0xFF0D6350),
    companionHighlight = Color(0xFF6CE0C5),
    companionCheek = Color(0xFFF28B9C),
    companionFace = Color(0xFFFBFAF9),
    companionRing = Color(0x3D117E66),
    recordingStageTop = Color(0xFFEAF5F2),
    recordingStageBottom = BrandPalette.PaperBackground
)

val DarkExtendedColors = ExtendedColors(
    isDark = true,
    brandPrimary = BrandPalette.DarkPrimary,
    brandPrimaryDeep = Color(0xFF1C8F77),
    brandPrimarySoft = BrandPalette.DarkPrimaryContainer,
    wordmarkPrimary = BrandPalette.DarkForeground,
    wordmarkAccent = BrandPalette.DarkPrimary,
    success = BrandPalette.DarkPrimary,
    successContainer = Color(0xFF183A33),
    onSuccessContainer = Color(0xFFA8E6D8),
    warning = BrandPalette.DarkWarning,
    warningContainer = Color(0xFF332610),
    onWarningContainer = Color(0xFFFAD388),
    info = BrandPalette.DarkAccent,
    infoContainer = Color(0xFF152E42),
    onInfoContainer = Color(0xFFB3DCFA),
    destructive = BrandPalette.DarkDestructive,
    destructiveContainer = Color(0xFF3A1A1C),
    mutedText = BrandPalette.DarkMutedForeground,
    subtleDivider = Color(0xFF282D37),
    selectedCardFill = Color(0xFF162C28),
    selectedCardBorder = BrandPalette.DarkPrimary,
    floatingNavBg = Color(0xF01C2027),
    floatingNavBorder = Color(0xFF353B47),
    navInactiveIcon = Color(0xFF9399A4),
    disabledBg = Color(0xFF2B303A),
    disabledContent = Color(0xFF6F7682),
    glowTop = Color(0x2E2EB89A),
    glowSecondary = Color(0x1C49A0DF),
    companionBody = Color(0xFF32C6A6),
    companionBodyDeep = Color(0xFF177E68),
    companionHighlight = Color(0xFF9BF2DD),
    companionCheek = Color(0xFFF58DA1),
    companionFace = Color(0xFF121C1A),
    companionRing = Color(0x4D2EB89A),
    recordingStageTop = Color(0xFF0E2924),
    recordingStageBottom = Color(0xFF101318)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
