package com.yash.futureyou.presentation.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import com.yash.futureyou.presentation.designsystem.BrandPalette
import com.yash.futureyou.presentation.designsystem.FutureYouDarkColorScheme
import com.yash.futureyou.presentation.designsystem.FutureYouLightColorScheme
import com.yash.futureyou.presentation.designsystem.LightExtendedColors

/**
 * Legacy compatibility shim forwarding to presentation/designsystem/Color.kt,
 * derived directly from frontend/src/index.css.
 */
internal val LightColors: ColorScheme = FutureYouLightColorScheme
internal val DarkColors: ColorScheme = FutureYouDarkColorScheme

object SemanticColors {
    val Warning = BrandPalette.WarningAmber
    val WarningContainer = LightExtendedColors.warningContainer
    val OnWarning = LightExtendedColors.onWarningContainer

    val Destructive = BrandPalette.DestructiveRed
    val DestructiveContainer = LightExtendedColors.destructiveContainer
    val OnDestructive = FutureYouLightColorScheme.onError

    val Success = BrandPalette.EmeraldPrimary
    val SuccessContainer = LightExtendedColors.successContainer
    val OnSuccess = FutureYouLightColorScheme.onPrimary

    val MutedForeground = BrandPalette.MutedForeground
    val MutedBackground = BrandPalette.MutedSurface
    val TabularNumbers = BrandPalette.InkForeground
}

@Composable
fun provideColorScheme(isSystemInDarkTheme: Boolean): ColorScheme {
    return if (isSystemInDarkTheme) DarkColors else LightColors
}
