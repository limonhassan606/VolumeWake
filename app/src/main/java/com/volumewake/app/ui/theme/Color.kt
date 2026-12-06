package com.volumewake.app.ui.theme

import androidx.compose.ui.graphics.Color

/** Brand palette: deep blue -> indigo -> violet, with a teal accent. Mirrors res/values/colors.xml. */
object Brand {
    val Blue = Color(0xFF1E3A8A)
    val Indigo = Color(0xFF4B3FC7)
    val Violet = Color(0xFF7C3AED)
    val Teal = Color(0xFF14B8A6)
}

/** Semantic status colours (kept constant across themes for instant recognition). */
object StatusColors {
    val Success = Color(0xFF22C55E)
    val SuccessDark = Color(0xFF16A34A)
    val Warning = Color(0xFFF59E0B)
}

internal val LightBackground = Color(0xFFF6F7FC)
internal val DarkBackground = Color(0xFF0E1020)
