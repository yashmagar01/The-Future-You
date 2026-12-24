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
    // Light mode tokens — calm sage-mint neutral canvas with crisp cards and emerald primary
    val PaperBackground = Color(0xFFEEF4F1)       // Subtle sage-tinted canvas (prevents flat white-on-white)
    val InkForeground = Color(0xFF15201D)         // Deep charcoal-pine ink for strong contrast
    val PureCard = Color(0xFFFDFEFE)              // Crisp elevated card surface separating from canvas
    val EmeraldPrimary = Color(0xFF0F7A62)        // --primary: richer educational emerald
    val EmeraldDark = Color(0xFF0A5C4A)           // --brand-green-dark: deep emerald hover/press
    val EmeraldLight = Color(0xFFD6EFE7)          // --brand-green-light: clear green pill/container tint
    val EmeraldSoft = Color(0xFFE0F1EC)           // --secondary: soft mint surface
    val EmeraldOnSoft = Color(0xFF0E4D3E)         // --secondary-foreground: high-contrast forest text
    val MutedSurface = Color(0xFFE3ECE8)          // --muted: sage-neutral muted fill
    val MutedForeground = Color(0xFF4C5B56)       // --muted-foreground: readable muted text
    val SlateAccent = Color(0xFF1D6CA5)           // --accent / --info
    val WarningAmber = Color(0xFFB8670A)          // --warning
    val DestructiveRed = Color(0xFFCA2121)        // --destructive
    val BorderLight = Color(0xFFC6D8D0)           // --border: soft green-grey hairline
    val InputLight = Color(0xFFB5CBC1)            // --input: clear input boundary

    // Dark mode tokens (deep pine-charcoal, harmonized with emerald accents)
    val DarkBackground = Color(0xFF111816)        // Deep charcoal with subtle pine undertone
    val DarkCard = Color(0xFF18221F)              // Distinct dark card surface
    val DarkSurfaceLow = Color(0xFF151E1B)
    val DarkSurfaceContainer = Color(0xFF1F2B27)
    val DarkSurfaceHigh = Color(0xFF24332E)
    val DarkSurfaceHighest = Color(0xFF2B3D37)
    val DarkForeground = Color(0xFFF2F7F5)
    val DarkMutedForeground = Color(0xFFB3C4BE)
    val DarkPrimary = Color(0xFF34C7A7)
    val DarkOnPrimary = Color(0xFF0B1915)
    val DarkPrimaryContainer = Color(0xFF153C33)
    val DarkOnPrimaryContainer = Color(0xFFADF0E0)
    val DarkAccent = Color(0xFF4FA8E6)
    val DarkWarning = Color(0xFFF6A823)
    val DarkDestructive = Color(0xFFE55858)
    val DarkBorder = Color(0xFF2E413B)
    val DarkInput = Color(0xFF3A5049)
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

    surfaceDim = Color(0xFFDCE7E1),
    surfaceBright = BrandPalette.PureCard,
    surfaceContainerLowest = BrandPalette.PureCard,
    surfaceContainerLow = Color(0xFFF2F7F4),
    surfaceContainer = BrandPalette.MutedSurface,
    surfaceContainerHigh = Color(0xFFD7E5DE),
    surfaceContainerHighest = Color(0xFFCADCD3),

    outline = BrandPalette.BorderLight,
    outlineVariant = Color(0xFFD4E2DC),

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
    subtleDivider = Color(0xFFD4E2DC),
    selectedCardFill = Color(0xFFDFF2EC),
    selectedCardBorder = BrandPalette.EmeraldPrimary,
    floatingNavBg = Color(0xF7F7FBF9),
    floatingNavBorder = Color(0xFFC4D8CF),
    navInactiveIcon = Color(0xFF51645D),
    disabledBg = Color(0xFFD8E2DD),
    disabledContent = Color(0xFF6B7B75),
    glowTop = Color(0x360F7A62),
    glowSecondary = Color(0x1C1D6CA5),
    companionBody = Color(0xFF149479),
    companionBodyDeep = Color(0xFF0A5C4A),
    companionHighlight = Color(0xFF6CE0C5),
    companionCheek = Color(0xFFF28B9C),
    companionFace = Color(0xFFF7FCFA),
    companionRing = Color(0x700F7A62),
    recordingStageTop = Color(0xFFDDF0EA),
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
    successContainer = Color(0xFF153C33),
    onSuccessContainer = Color(0xFFADF0E0),
    warning = BrandPalette.DarkWarning,
    warningContainer = Color(0xFF332610),
    onWarningContainer = Color(0xFFFAD388),
    info = BrandPalette.DarkAccent,
    infoContainer = Color(0xFF152E42),
    onInfoContainer = Color(0xFFB3DCFA),
    destructive = BrandPalette.DarkDestructive,
    destructiveContainer = Color(0xFF3A1A1C),
    mutedText = BrandPalette.DarkMutedForeground,
    subtleDivider = Color(0xFF283933),
    selectedCardFill = Color(0xFF15302A),
    selectedCardBorder = BrandPalette.DarkPrimary,
    floatingNavBg = Color(0xF216201D),
    floatingNavBorder = Color(0xFF2F443D),
    navInactiveIcon = Color(0xFF90A79F),
    disabledBg = Color(0xFF26342F),
    disabledContent = Color(0xFF6B7F78),
    glowTop = Color(0x4234C7A7),
    glowSecondary = Color(0x244FA8E6),
    companionBody = Color(0xFF32C6A6),
    companionBodyDeep = Color(0xFF177E68),
    companionHighlight = Color(0xFF9BF2DD),
    companionCheek = Color(0xFFF58DA1),
    companionFace = Color(0xFF121C1A),
    companionRing = Color(0x8834C7A7),
    recordingStageTop = Color(0xFF0E2924),
    recordingStageBottom = Color(0xFF101715)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }
