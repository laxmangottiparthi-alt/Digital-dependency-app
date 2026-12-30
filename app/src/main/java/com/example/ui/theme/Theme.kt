package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

private val LightColorScheme = lightColorScheme(
    primary = BrandPurple,
    onPrimary = Color.White,
    primaryContainer = SoftPurpleBg,
    onPrimaryContainer = BrandPurpleDeep,
    secondary = AccentBlue,
    onSecondary = Color.White,
    secondaryContainer = AccentBlueBg,
    onSecondaryContainer = InkDark,
    tertiary = AccentGreen,
    onTertiary = Color.White,
    tertiaryContainer = AccentGreenBg,
    onTertiaryContainer = InkDark,
    background = SurfaceCanvasLight,
    onBackground = InkDark,
    surface = CardWhite,
    onSurface = InkDark,
    surfaceVariant = SurfaceCanvasLight,
    onSurfaceVariant = MutedSlate,
    outline = DividerLineLight,
    outlineVariant = SoftPurpleBorder,
    error = DangerRose,
    onError = Color.White,
    errorContainer = DangerRoseBg,
    onErrorContainer = DangerRose
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkCanvas,
    primaryContainer = DarkSoftPurple,
    onPrimaryContainer = DarkInk,
    secondary = AccentBlueEnd,
    onSecondary = DarkCanvas,
    secondaryContainer = Color(0xFF1F3248),
    onSecondaryContainer = DarkInk,
    tertiary = Color(0xFF6DD4AE),
    onTertiary = DarkCanvas,
    tertiaryContainer = Color(0xFF1E3B33),
    onTertiaryContainer = DarkInk,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkMuted,
    outline = DarkLine,
    outlineVariant = DarkLine,
    error = Color(0xFFEF8F8F),
    onError = DarkCanvas,
    errorContainer = Color(0xFF422327),
    onErrorContainer = Color(0xFFFFD3D3)
)

@Immutable
data class ExtendedColors(
    val isDark: Boolean,
    val learningColor: Color,
    val learningBg: Color,
    val productiveColor: Color,
    val productiveBg: Color,
    val entertainmentColor: Color,
    val entertainmentBg: Color,
    val violetBg: Color,
    val softPanelBg: Color,
    val softPanelBorder: Color,
    val barTrack: Color
)

private val LightExtendedColors = ExtendedColors(
    isDark = false,
    learningColor = AccentBlue,
    learningBg = AccentBlueBg,
    productiveColor = AccentGreen,
    productiveBg = AccentGreenBg,
    entertainmentColor = AccentOrange,
    entertainmentBg = AccentOrangeBg,
    violetBg = AccentVioletBg,
    softPanelBg = SoftPurpleBg,
    softPanelBorder = SoftPurpleBorder,
    barTrack = Color(0xFFF0F1F7)
)

private val DarkExtendedColors = ExtendedColors(
    isDark = true,
    learningColor = Color(0xFF7CB8F5),
    learningBg = Color(0xFF1D2F45),
    productiveColor = Color(0xFF65CFAA),
    productiveBg = Color(0xFF1A362E),
    entertainmentColor = Color(0xFFF4B172),
    entertainmentBg = Color(0xFF3E2B1E),
    violetBg = DarkSoftPurple,
    softPanelBg = DarkSoftPurple,
    softPanelBorder = DarkLine,
    barTrack = Color(0xFF342C48)
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

private val DigitalBalanceShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun DigitalBalanceTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit
) {
    val useDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val colors = if (useDark) DarkColorScheme else LightColorScheme
    val extended = if (useDark) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colors,
            typography = DigitalBalanceTypography,
            shapes = DigitalBalanceShapes,
            content = content
        )
    }
}

object BalanceTheme {
    val extended: ExtendedColors
        @Composable get() = LocalExtendedColors.current
}
