package com.yash.futureyou.presentation.designsystem

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

val FutureYouShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

object AppShapes {
    val Badge = RoundedCornerShape(8.dp)
    val Button = RoundedCornerShape(16.dp)
    val Pill = RoundedCornerShape(percent = 50)
    val Card = RoundedCornerShape(18.dp)
    val CardHero = RoundedCornerShape(24.dp)
    val OptionRow = RoundedCornerShape(16.dp)
    val Input = RoundedCornerShape(16.dp)
    val Sheet = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    val FloatingNav = RoundedCornerShape(32.dp)
    val SpeechBubble = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp)
    val ChatUser = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 6.dp)
    val ChatBot = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 6.dp)
}
