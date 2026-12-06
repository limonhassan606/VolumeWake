package com.volumewake.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Friendly, rounded-feeling type scale: a clean sans-serif with slightly heavier weights and
 * generous line height. The font family is a single constant, so a bundled rounded font
 * (for example Nunito or Quicksand, both OFL) can be dropped into res/font and used here
 * without touching any screen.
 */
private val Rounded: FontFamily = FontFamily.SansSerif

private fun style(weight: FontWeight, size: Int, line: Int, spacing: Double = 0.0) = TextStyle(
    fontFamily = Rounded,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = line.sp,
    letterSpacing = spacing.sp,
)

val AppTypography = Typography(
    displayLarge = style(FontWeight.ExtraBold, 52, 60, -0.5),
    displayMedium = style(FontWeight.ExtraBold, 42, 50, -0.25),
    displaySmall = style(FontWeight.Bold, 34, 42),
    headlineLarge = style(FontWeight.Bold, 30, 38),
    headlineMedium = style(FontWeight.Bold, 26, 34),
    headlineSmall = style(FontWeight.Bold, 22, 30),
    titleLarge = style(FontWeight.Bold, 20, 28),
    titleMedium = style(FontWeight.SemiBold, 16, 24, 0.1),
    titleSmall = style(FontWeight.SemiBold, 14, 20, 0.1),
    bodyLarge = style(FontWeight.Normal, 16, 24, 0.2),
    bodyMedium = style(FontWeight.Normal, 14, 21, 0.2),
    bodySmall = style(FontWeight.Normal, 12, 18, 0.3),
    labelLarge = style(FontWeight.SemiBold, 14, 20, 0.2),
    labelMedium = style(FontWeight.SemiBold, 12, 16, 0.4),
    labelSmall = style(FontWeight.Medium, 11, 16, 0.4),
)
