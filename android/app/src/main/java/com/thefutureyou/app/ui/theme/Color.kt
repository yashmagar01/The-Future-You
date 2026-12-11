package com.thefutureyou.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// The Future You Brand Colors
// Primary: Deep Teal/Emerald - represents growth, clarity, communication
// Secondary: Warm Coral - represents energy, speaking, action
// Background: Warm off-white / Deep charcoal for dark mode

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF0D9488),           // Teal 600 - Brand primary
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),  // Teal 100
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFFF97316),         // Orange 500 - Warm accent
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFEDD5),
    onSecondaryContainer = Color(0xFF431407),
    tertiary = Color(0xFF7C3AED),          // Violet 600 - AI/Insights
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFEDE9FE),
    onTertiaryContainer = Color(0xFF2E1065),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEF2F2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = Color(0xFFFAFAF9),        // Stone 50 - Warm paper
    onBackground = Color(0xFF1C1917),      // Stone 900
    surface = Color.White,
    onSurface = Color(0xFF1C1917),
    surfaceVariant = Color(0xFFF5F5F4),    // Stone 100
    onSurfaceVariant = Color(0xFF44403C),  // Stone 600
    outline = Color(0xFFD6D3D1),           // Stone 300
    outlineVariant = Color(0xFFE7E5E4),    // Stone 200
    shadow = Color(0xFF000000),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2D2A29),
    inverseOnSurface = Color(0xFFFAFAF9),
    inversePrimary = Color(0xFF5EEAD4)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF5EEAD4),           // Teal 300
    onPrimary = Color(0xFF042F2E),
    primaryContainer = Color(0xFF0F766E),  // Teal 700
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFFFB923C),         // Orange 400
    onSecondary = Color(0xFF431407),
    secondaryContainer = Color(0xFFC2410C), // Orange 700
    onSecondaryContainer = Color(0xFFFFEDD5),
    tertiary = Color(0xFFA78BFA),          // Violet 400
    onTertiary = Color(0xFF2E1065),
    tertiaryContainer = Color(0xFF6D28D9), // Violet 700
    onTertiaryContainer = Color(0xFFEDE9FE),
    error = Color(0xFFF87171),
    onError = Color(0xFF7F1D1D),
    errorContainer = Color(0xFF991B1B),
    onErrorContainer = Color(0xFFFEF2F2),
    background = Color(0xFF0C0A09),        // Stone 950
    onBackground = Color(0xFFFAFAF9),
    surface = Color(0xFF1C1917),           // Stone 900
    onSurface = Color(0xFFFAFAF9),
    surfaceVariant = Color(0xFF2D2A29),    // Stone 800
    onSurfaceVariant = Color(0xFFD6D3D1),  // Stone 300
    outline = Color(0xFF78716C),           // Stone 500
    outlineVariant = Color(0xFF44403C),    // Stone 600
    shadow = Color(0xFF000000),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFFAFAF9),
    inverseOnSurface = Color(0xFF1C1917),
    inversePrimary = Color(0xFF0D9488)
)

@Composable
fun TheFutureYouTheme(
    darkTheme: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = Shapes,
        content = content
    )
}

// Custom color extensions for semantic colors
val androidx.compose.ui.graphics.Color.brandPrimary: Color
    get() = MaterialTheme.colorScheme.primary

val androidx.compose.ui.graphics.Color.brandSecondary: Color
    get() = MaterialTheme.colorScheme.secondary

val androidx.compose.ui.graphics.Color.brandTertiary: Color
    get() = MaterialTheme.colorScheme.tertiary

val androidx.compose.ui.graphics.Color.surfaceElevated: Color
    get() = if (MaterialTheme.colorScheme.isDark) MaterialTheme.colorScheme.surface.copy(alpha = 0.95f) else MaterialTheme.colorScheme.surface