package com.fangshen.manual.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import com.fangshen.manual.model.ThemeMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

internal val LocalDarkMode = staticCompositionLocalOf { false }

internal fun gray(level: Int) = Color(level, level, level)

// 包括错误提示、选中态和反色控件，所有 Material 色值都保持中性。
internal val DarkColors = darkColorScheme(
    primary = gray(238),
    onPrimary = gray(20),
    primaryContainer = gray(70),
    onPrimaryContainer = Color.White,
    inversePrimary = gray(53),
    secondary = gray(209),
    onSecondary = gray(24),
    secondaryContainer = gray(59),
    onSecondaryContainer = gray(248),
    tertiary = gray(195),
    onTertiary = gray(16),
    tertiaryContainer = gray(51),
    onTertiaryContainer = gray(244),
    background = gray(13),
    onBackground = gray(242),
    surface = gray(18),
    onSurface = gray(242),
    surfaceVariant = gray(48),
    onSurfaceVariant = gray(197),
    surfaceTint = Color.Transparent,
    inverseSurface = gray(233),
    inverseOnSurface = gray(23),
    error = Color.White,
    onError = gray(16),
    errorContainer = gray(76),
    onErrorContainer = Color.White,
    outline = gray(142),
    outlineVariant = gray(79),
    scrim = Color.Black,
    surfaceBright = gray(62),
    surfaceDim = gray(14),
    surfaceContainerLowest = gray(8),
    surfaceContainerLow = gray(24),
    surfaceContainer = gray(30),
    surfaceContainerHigh = gray(37),
    surfaceContainerHighest = gray(46),
)

/** 药物分类标记只在浅色主题中使用原来的标签颜色。 */
@Composable
internal fun drugMarkerColor(original: Color): Color =
    if (LocalDarkMode.current) DarkColors.onSurfaceVariant else original

val LightColors = lightColorScheme(
    primary = Color(0xFF6750A4),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFEADDFF),
    onPrimaryContainer = Color(0xFF21005D),
    secondary = Color(0xFF625B71),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE8DEF8),
    onSecondaryContainer = Color(0xFF1D192B),
    tertiary = Color(0xFF7D5260),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFD8E4),
    onTertiaryContainer = Color(0xFF31111D),
    error = Color(0xFFB3261E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9DEDC),
    onErrorContainer = Color(0xFF410E0B),
    background = Color(0xFFFEF7FF),
    onBackground = Color(0xFF1D1B20),
    surface = Color(0xFFFEF7FF),
    onSurface = Color(0xFF1D1B20),
    surfaceVariant = Color(0xFFE7E0EC),
    onSurfaceVariant = Color(0xFF49454F),
    outline = Color(0xFF79747E),
    outlineVariant = Color(0xFFCAC4D0),
    surfaceTint = Color(0xFF6750A4),
    inverseSurface = Color(0xFF322F35),
    inverseOnSurface = Color(0xFFF5EFF7),
    inversePrimary = Color(0xFFD0BCFF),
    surfaceContainerLow = Color(0xFFF7F2FA),
    surfaceContainer = Color(0xFFF3EDF7),
    surfaceContainerHigh = Color(0xFFECE6F0),
    surfaceContainerHighest = Color(0xFFE6E0E9),
)

val AppShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(4.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(16.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FangShenTheme(
    mode: ThemeMode,
    content: @Composable () -> Unit,
) {
    val dark = mode.isDark(isSystemInDarkTheme())
    CompositionLocalProvider(LocalDarkMode provides dark) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            shapes = AppShapes,
            typography = MapleTypography,
            motionScheme = MotionScheme.expressive(),
            content = content,
        )
    }
}
