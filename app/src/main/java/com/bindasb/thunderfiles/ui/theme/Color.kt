package com.bindasb.thunderfiles.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.bindasb.thunderfiles.model.ExpressiveAccent

// Thunder Pulse (Electric Indigo -> Vibrant Pink)
val ThunderPrimaryLight = Color(0xFF4F46E5)
val ThunderSecondaryLight = Color(0xFFEC4899)
val ThunderTertiaryLight = Color(0xFF06B6D4)

val ThunderPrimaryDark = Color(0xFFA5B4FC)
val ThunderSecondaryDark = Color(0xFFF472B6)
val ThunderTertiaryDark = Color(0xFF67E8F9)

// Emerald Surge (Cyan -> Emerald)
val EmeraldPrimaryLight = Color(0xFF059669)
val EmeraldSecondaryLight = Color(0xFF0EA5E9)
val EmeraldPrimaryDark = Color(0xFF6EE7B7)
val EmeraldSecondaryDark = Color(0xFF7DD3FC)

// Sunset Bloom (Coral -> Violet)
val SunsetPrimaryLight = Color(0xFFE11D48)
val SunsetSecondaryLight = Color(0xFF9333EA)
val SunsetPrimaryDark = Color(0xFFFDA4AF)
val SunsetSecondaryDark = Color(0xFFD8B4FE)

fun expressiveHeroGradient(accent: ExpressiveAccent): Brush = when (accent) {
    ExpressiveAccent.THUNDER_PULSE -> Brush.linearGradient(
        listOf(Color(0xFF4F46E5), Color(0xFF9333EA), Color(0xFFEC4899))
    )
    ExpressiveAccent.EMERALD_SURGE -> Brush.linearGradient(
        listOf(Color(0xFF0284C7), Color(0xFF0D9488), Color(0xFF10B981))
    )
    ExpressiveAccent.SUNSET_BLOOM -> Brush.linearGradient(
        listOf(Color(0xFFE11D48), Color(0xFFDB2777), Color(0xFF7C3AED))
    )
}
