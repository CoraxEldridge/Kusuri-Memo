package com.fangshen.manual.ui.theme

import com.fangshen.manual.model.VisualMode
import ui.feice.mochi.anim.LocalMochiReduceMotion
import ui.feice.mochi.anim.mochiReduceMotion
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.fangshen.manual.model.ThemeMode
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp
import ui.feice.mochi.ios.Ios
import ui.feice.mochi.ios.IosPalette
import ui.feice.mochi.ios.iosColorScheme
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiGraphics
import ui.feice.mochi.theme.MochiLooks
import ui.feice.mochi.theme.MochiTheme

internal val LocalVisualMode = staticCompositionLocalOf { VisualMode.BALANCED }
internal val LocalDarkMode = staticCompositionLocalOf { false }

internal fun iosDarkDrugColor(color: Color): Color = when {
    color == Color.Black -> IosPalette.Dark.gray
    color.luminance() < 0.18f -> lerp(color, Color.White, 0.46f)
    else -> color
}

@Composable
internal fun drugMarkerColor(original: Color): Color =
    if (LocalDarkMode.current) iosDarkDrugColor(original) else original

private val IosLightScheme = iosColorScheme(isDark = false)

// Material 页面沿用同一组 iOS 颜色。分组卡片使用白色，与浅灰页面区分。
internal val IosMaterialLightColors = with(IosLightScheme) {
    lightColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = Color(0xFFDDEEFF),
        onPrimaryContainer = Color(0xFF003A70),
        secondary = Color(0xFF515159),
        onSecondary = Color.White,
        secondaryContainer = Color(0xFFE5E5EA),
        onSecondaryContainer = onSurface,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = Color(0xFFE8E7FC),
        onTertiaryContainer = onSurface,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = Color.Transparent,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        error = error,
        onError = onError,
        errorContainer = Color(0xFFFFE4E3),
        onErrorContainer = Color(0xFF821613),
        outline = Color(0xFF777780),
        outlineVariant = outline,
        scrim = scrim,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = Color(0xFFF6F6FA),
        surfaceContainer = surfaceContainerLowest,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
    )
}

internal val IosMaterialDarkColors = with(iosColorScheme(isDark = true)) {
    darkColorScheme(
        primary = primary,
        onPrimary = background,
        primaryContainer = lerp(surfaceContainer, primary, 0.28f),
        onPrimaryContainer = lerp(primary, Color.White, 0.55f),
        secondary = secondary,
        onSecondary = background,
        secondaryContainer = surfaceContainerHigh,
        onSecondaryContainer = onSurface,
        tertiary = tertiary,
        onTertiary = background,
        tertiaryContainer = lerp(surfaceContainer, tertiary, 0.27f),
        onTertiaryContainer = lerp(tertiary, Color.White, 0.57f),
        background = background,
        onBackground = onBackground,
        surface = surfaceContainer,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = Color.Transparent,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        inversePrimary = inversePrimary,
        error = error,
        onError = background,
        errorContainer = lerp(surfaceContainer, error, 0.22f),
        onErrorContainer = lerp(error, Color.White, 0.55f),
        outline = IosPalette.Dark.gray,
        outlineVariant = outline,
        scrim = scrim,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest,
    )
}

private val IosMaterialShapes = Shapes(
    extraSmall = MochiRoundedRectangle(6.dp),
    small = MochiRoundedRectangle(10.dp),
    medium = MochiRoundedRectangle(14.dp),
    large = MochiRoundedRectangle(20.dp),
    extraLarge = MochiRoundedRectangle(28.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FangShenTheme(
    mode: ThemeMode,
    visuals: VisualMode = VisualMode.BALANCED,
    content: @Composable () -> Unit,
) {
    val dark = mode.isDark(isSystemInDarkTheme())
    val reduceMotion = mochiReduceMotion() || visuals == VisualMode.LIGHTWEIGHT
    CompositionLocalProvider(
        LocalDarkMode provides dark,
        LocalVisualMode provides visuals,
        LocalMochiReduceMotion provides reduceMotion,
    ) {
        MaterialExpressiveTheme(
            colorScheme = if (dark) IosMaterialDarkColors else IosMaterialLightColors,
            shapes = IosMaterialShapes,
            typography = MapleTypography,
            motionScheme = MotionScheme.standard(),
        ) {
            val glassSupported = MochiGraphics.shaders
            val look = remember(glassSupported, visuals) {
                MochiLooks.Ios.customize {
                    if (!glassSupported || visuals == VisualMode.LIGHTWEIGHT) glass = null
                    if (visuals == VisualMode.LIGHTWEIGHT) topBar = null
                }
            }
            MochiTheme(look = look, isDark = dark, systemBarAppearance = false) {
                content()
            }
        }
    }
}
