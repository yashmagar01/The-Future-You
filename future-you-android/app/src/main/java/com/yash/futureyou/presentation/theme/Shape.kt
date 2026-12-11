package com.yash.futureyou.presentation.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// =============================================================================
// FUTURE YOU SHAPE SYSTEM
// Based on DESIGN.md: 10px base radius, no pills except status dots
// =============================================================================

val FutureYouShapes = Shapes(
    // Extra small (4dp) - badges, small chips
    extraSmall = RoundedCornerShape(4.dp),

    // Small (8dp) - buttons, inputs, standard chips
    small = RoundedCornerShape(8.dp),

    // Medium (10dp) - DESIGN.md base radius
    medium = RoundedCornerShape(10.dp),

    // Large (12dp) - cards, sheets
    large = RoundedCornerShape(12.dp),

    // Extra large (28dp) - FABs, bottom sheets top corners
    extraLarge = RoundedCornerShape(28.dp),
)

// Custom shapes for specific components
object CustomShapes {
    // Pill shape (ONLY for status dots per DESIGN.md)
    val Pill = RoundedCornerShape(100.dp)

    // Full circle (avatars, FAB icons)
    val Circle = RoundedCornerShape(50.dp)

    // Top-only radius (bottom sheets)
    val TopOnly = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 0.dp, bottomEnd = 0.dp)

    // Card with slightly larger radius for emphasis
    val CardEmphasis = RoundedCornerShape(16.dp)
}