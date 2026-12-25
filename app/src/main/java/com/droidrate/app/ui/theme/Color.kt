package com.droidrate.app.ui.theme

import androidx.compose.ui.graphics.Color

val Seed = Color(0xFF4F46E5)
val PrimaryLight = Color(0xFF3F37C9)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFE0DEFF)
val OnPrimaryContainerLight = Color(0xFF1E1A5B)

val SecondaryLight = Color(0xFF4A6572)
val SecondaryContainerLight = Color(0xFFD3EAF3)
val TertiaryLight = Color(0xFF7A4E8C)

val PrimaryDark = Color(0xFFC4C2FF)
val OnPrimaryDark = Color(0xFF25206B)
val PrimaryContainerDark = Color(0xFF383194)
val OnPrimaryContainerDark = Color(0xFFE4E1FF)
val SecondaryDark = Color(0xFFB2CEDB)
val SecondaryContainerDark = Color(0xFF314B57)
val TertiaryDark = Color(0xFFE1B5F2)

val ScoreExcellent = Color(0xFF10B981)
val ScoreGood = Color(0xFF3B82F6)
val ScoreFair = Color(0xFFF59E0B)
val ScorePoor = Color(0xFFEF4444)
val HeroGradientStart = Color(0xFF312E81)
val HeroGradientMid = Color(0xFF4338CA)
val HeroGradientEnd = Color(0xFF0F766E)

fun scoreColor(score: Double): Color = when {
    score >= 8.5 -> ScoreExcellent
    score >= 7.0 -> ScoreGood
    score >= 5.0 -> ScoreFair
    else -> ScorePoor
}
