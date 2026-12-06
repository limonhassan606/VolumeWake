package com.volumewake.app.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.volumewake.app.core.ThemeMode

private val LightScheme = lightColorScheme(
    primary = Color(0xFF3B3FC4),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE1E3FF),
    onPrimaryContainer = Color(0xFF0B0F5C),
    secondary = Brand.Violet,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFEBDDFF),
    onSecondaryContainer = Color(0xFF2A0A66),
    tertiary = Color(0xFF0B8F83),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFB9F2EA),
    onTertiaryContainer = Color(0xFF00201D),
    background = LightBackground,
    onBackground = Color(0xFF1A1B2E),
    surface = Color(0xFFFBFBFF),
    onSurface = Color(0xFF1A1B2E),
    surfaceVariant = Color(0xFFE5E6F3),
    onSurfaceVariant = Color(0xFF46485C),
    outline = Color(0xFF777A92),
    outlineVariant = Color(0xFFC8CADD),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF0F1FA),
    surfaceContainerHigh = Color(0xFFE9EAF6),
    surfaceContainerHighest = Color(0xFFE2E3F1),
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFB4B9FF),
    onPrimary = Color(0xFF14187A),
    primaryContainer = Color(0xFF2B2FA0),
    onPrimaryContainer = Color(0xFFE1E3FF),
    secondary = Color(0xFFD3BBFF),
    onSecondary = Color(0xFF3F1B86),
    secondaryContainer = Color(0xFF5A38A8),
    onSecondaryContainer = Color(0xFFEBDDFF),
    tertiary = Color(0xFF5ED9CB),
    onTertiary = Color(0xFF003733),
    tertiaryContainer = Color(0xFF00504A),
    onTertiaryContainer = Color(0xFFB9F2EA),
    background = DarkBackground,
    onBackground = Color(0xFFE4E4F4),
    surface = Color(0xFF131528),
    onSurface = Color(0xFFE4E4F4),
    surfaceVariant = Color(0xFF2A2C42),
    onSurfaceVariant = Color(0xFFC6C8DC),
    outline = Color(0xFF8F91A8),
    outlineVariant = Color(0xFF42445A),
    surfaceContainerLowest = Color(0xFF0B0C1A),
    surfaceContainerLow = Color(0xFF171A30),
    surfaceContainer = Color(0xFF1B1E36),
    surfaceContainerHigh = Color(0xFF232640),
    surfaceContainerHighest = Color(0xFF2D3049),
)

/** True black backgrounds for OLED screens. */
private fun ColorScheme.toAmoled(): ColorScheme = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0A0A10),
    surfaceContainer = Color(0xFF101018),
    surfaceContainerHigh = Color(0xFF171722),
    surfaceContainerHighest = Color(0xFF1E1E2B),
)

/** Generous corner radii give the whole app its soft, rounded character. */
private val AppShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(36.dp),
)

/** Whether the app is rendered dark for the given setting (also used to style the system bars). */
@Composable
fun isAppDark(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK, ThemeMode.AMOLED -> true
}

@Composable
fun VolumeWakeTheme(
    mode: ThemeMode,
    dynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val dark = isAppDark(mode)
    val context = LocalContext.current
    val base = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkScheme
        else -> LightScheme
    }
    val scheme = if (mode == ThemeMode.AMOLED && dark) base.toAmoled() else base
    MaterialTheme(
        colorScheme = scheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
