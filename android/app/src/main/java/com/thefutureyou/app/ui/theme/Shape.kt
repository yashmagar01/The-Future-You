package com.thefutureyou.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

// The Future You Shape System
// Subtle, organic rounded corners that feel human and approachable
// Not too round (childish), not too sharp (clinical)

val Shapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),   // Chips, badges, small pills
    small = RoundedCornerShape(8.dp),        // Buttons, input fields, small cards
    medium = RoundedCornerShape(16.dp),      // Cards, dialogs, sheets
    large = RoundedCornerShape(24.dp),       // Large cards, modals, hero sections
    extraLarge = RoundedCornerShape(32.dp)   // Full-screen containers, onboarding
)

// Custom shape extensions for specific use cases
val RoundedCornerShape.characterContainer: RoundedCornerShape
    get() = RoundedCornerShape(28.dp)  // Character display area

val RoundedCornerShape.recordingButton: RoundedCornerShape
    get() = RoundedCornerShape(100.dp) // Circular recording button

val RoundedCornerShape.progressIndicator: RoundedCornerShape
    get() = RoundedCornerShape(8.dp)   // Progress bars, streak indicators

val RoundedCornerShape.sheetHandle: RoundedCornerShape
    get() = RoundedCornerShape(2.5.dp) // Bottom sheet drag handle