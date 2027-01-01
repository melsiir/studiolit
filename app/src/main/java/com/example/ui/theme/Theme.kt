// Provides the Material 3 theme configured with iOS-inspired grouped surfaces, shapes, and extended semantic colors.
package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

data class StudioExtendedColors(
    val savingsAccent: Color,
    val savingsContainer: Color,
    val cacheAccent: Color,
    val cacheContainer: Color,
    val warningAccent: Color,
    val warningContainer: Color,
    val blockedAccent: Color,
    val blockedContainer: Color,
    val hairline: Color,
    val textTertiary: Color,
    val isDark: Boolean,
)

private val LightExtendedColors = StudioExtendedColors(
    savingsAccent = IosMintLight,
    savingsContainer = EmeraldContainerLight,
    cacheAccent = IosTealLight,
    cacheContainer = SkyContainerLight,
    warningAccent = IosAmberLight,
    warningContainer = AmberContainerLight,
    blockedAccent = IosRedLight,
    blockedContainer = RedContainerLight,
    hairline = LightBorder,
    textTertiary = LightTextTertiary,
    isDark = false,
)

private val DarkExtendedColors = StudioExtendedColors(
    savingsAccent = IosMintDark,
    savingsContainer = EmeraldContainerDark,
    cacheAccent = IosTealDark,
    cacheContainer = SkyContainerDark,
    warningAccent = IosAmberDark,
    warningContainer = AmberContainerDark,
    blockedAccent = IosRedDark,
    blockedContainer = RedContainerDark,
    hairline = DarkBorder,
    textTertiary = DarkTextTertiary,
    isDark = true,
)

val LocalStudioColors = staticCompositionLocalOf { LightExtendedColors }

private val StudioLightColorScheme = lightColorScheme(
    primary = IosBlueLight,
    onPrimary = Color.White,
    primaryContainer = SkyContainerLight,
    onPrimaryContainer = IosBlueLight,
    secondary = IosMintLight,
    onSecondary = Color.White,
    secondaryContainer = EmeraldContainerLight,
    onSecondaryContainer = IosMintLight,
    tertiary = IosIndigoLight,
    background = LightBackground,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceSubtle,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurface,
    surfaceContainer = LightBackground,
    surfaceContainerHigh = LightSurfaceElevated,
    surfaceContainerHighest = LightSurfaceSubtle,
    outline = LightBorder,
    outlineVariant = LightSurfaceSubtle,
    error = IosRedLight,
    errorContainer = RedContainerLight,
    onErrorContainer = IosRedLight,
)

private val StudioDarkColorScheme = darkColorScheme(
    primary = IosBlueDark,
    onPrimary = Color.White,
    primaryContainer = SkyContainerDark,
    onPrimaryContainer = IosTealDark,
    secondary = IosMintDark,
    onSecondary = Color(0xFF022C22),
    secondaryContainer = EmeraldContainerDark,
    onSecondaryContainer = IosMintDark,
    tertiary = IosIndigoDark,
    background = DarkBackground,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    surfaceContainerLowest = DarkBackground,
    surfaceContainerLow = DarkSurface,
    surfaceContainer = DarkSurface,
    surfaceContainerHigh = DarkSurfaceElevated,
    surfaceContainerHighest = DarkSurfaceSubtle,
    outline = DarkBorder,
    outlineVariant = DarkSurfaceElevated,
    error = IosRedDark,
    errorContainer = RedContainerDark,
    onErrorContainer = IosRedDark,
)

private val StudioShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun StudioLiteTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) StudioDarkColorScheme else StudioLightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors
    val view = LocalView.current

    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalStudioColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = StudioLiteTypography,
            shapes = StudioShapes,
            content = content,
        )
    }
}
